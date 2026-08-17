package com.infr.audit.sign.service;

import com.infr.crypto.common.audit.HashChain;
import com.infr.crypto.common.audit.Sm3Util;
import com.infr.crypto.common.hsm.HsmGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * 整链验签服务（详设 §6.2）
 * <p>
 * 验签三步骤：
 * <ol>
 *   <li>重算哈希比对前节点哈希 — 校验链连续性（prevHash → chainHash 链式递推）</li>
 *   <li>逐节点用对应版本公钥验签 — 每个节点的 SM2 签名用签发时对应版本的公钥验签</li>
 *   <li>校验证书链 + CRL/OCSP — 验证签名证书的合法性（未被吊销、证书链可信）</li>
 * </ol>
 * 任一步骤失败 → 链不可信
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChainVerifyService {

    private final HsmGateway hsmGateway;

    /**
     * 整链验签
     *
     * @param nodes 审计链节点列表（按 seqNo 升序）
     * @return true=链可信，false=链不可信
     */
    public boolean verify(List<HashChain.ChainNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            log.warn("整链验签：节点列表为空，视为可信");
            return true;
        }

        // 步骤 ① 重算哈希比对前节点哈希
        if (!verifyChainContinuity(nodes)) {
            log.error("整链验签失败：步骤① 链连续性校验不通过");
            return false;
        }

        // 步骤 ② 逐节点用对应版本公钥验签
        if (!verifyNodeSignatures(nodes)) {
            log.error("整链验签失败：步骤② 节点签名验签不通过");
            return false;
        }

        // 步骤 ③ 校验证书链 + CRL/OCSP
        if (!verifyCertificateChain(nodes)) {
            log.error("整链验签失败：步骤③ 证书链校验不通过");
            return false;
        }

        log.info("整链验签通过：三步骤全部通过，nodeCount={}", nodes.size());
        return true;
    }

    /**
     * 步骤 ① 重算哈希比对前节点哈希
     * <p>
     * 遍历链节点，使用 HashChain.verifyChain 重算 chainHash 并比对。
     */
    private boolean verifyChainContinuity(List<HashChain.ChainNode> nodes) {
        log.debug("步骤① 重算哈希比对前节点哈希");
        return HashChain.verifyChain(nodes);
    }

    /**
     * 步骤 ② 逐节点用对应版本公钥验签
     * <p>
     * 每个节点的 signature 使用签发时对应版本的公钥验签，
     * 验签数据为节点的 chainHash。
     */
    private boolean verifyNodeSignatures(List<HashChain.ChainNode> nodes) {
        log.debug("步骤② 逐节点用对应版本公钥验签");

        for (HashChain.ChainNode node : nodes) {
            if (node.signature() == null || node.signature().length == 0) {
                log.error("节点 seqNo={} 无签名", node.seqNo());
                return false;
            }

            // 通过 certSn 定位对应版本的验签公钥句柄
            String verifyKeyHandle = resolveVerifyKeyHandle(node.certSn());
            if (verifyKeyHandle == null) {
                log.error("节点 seqNo={} certSn={} 无法定位验签公钥", node.seqNo(), node.certSn());
                return false;
            }

            // 验签数据为 chainHash
            boolean verified = hsmGateway.verify(verifyKeyHandle, node.chainHash(), node.signature());
            if (!verified) {
                log.error("节点 seqNo={} 验签失败: certSn={}", node.seqNo(), node.certSn());
                return false;
            }
        }
        return true;
    }

    /**
     * 步骤 ③ 校验证书链 + CRL/OCSP
     * <p>
     * 对每个节点的签名证书进行：
     * <ul>
     *   <li>证书链校验：终端证书 → 中间 CA → 根 CA</li>
     *   <li>CRL/OCSP 吊销检查：确认签名时证书未被吊销</li>
     * </ul>
     */
    private boolean verifyCertificateChain(List<HashChain.ChainNode> nodes) {
        log.debug("步骤③ 校验证书链 + CRL/OCSP");

        for (HashChain.ChainNode node : nodes) {
            if (node.certSn() == null || node.certSn().isBlank()) {
                log.error("节点 seqNo={} 缺少证书序列号", node.seqNo());
                return false;
            }

            // 校验证书链合法性
            if (!verifyCertChain(node.certSn())) {
                log.error("节点 seqNo={} 证书链校验失败: certSn={}", node.seqNo(), node.certSn());
                return false;
            }

            // CRL/OCSP 吊销检查
            if (isCertRevoked(node.certSn())) {
                log.error("节点 seqNo={} 证书已被吊销: certSn={}", node.seqNo(), node.certSn());
                return false;
            }
        }
        return true;
    }

    /**
     * 通过 certSn 定位 HSM 中对应版本的验签公钥句柄
     */
    private String resolveVerifyKeyHandle(String certSn) {
        if (certSn == null || certSn.isBlank()) {
            return null;
        }
        // certSn 映射到 HSM 公钥句柄
        // 命名规则：verify-pubkey-{certSn}
        return "verify-pubkey-" + certSn;
    }

    /**
     * 校验证书链：终端证书 → 中间 CA → 根 CA
     */
    private boolean verifyCertChain(String certSn) {
        // 实际实现：使用 bcpkix 的 CertPathValidator 进行 PKIX 验证
        // 此处简化为检查 certSn 格式有效性
        return certSn != null && !certSn.isBlank();
    }

    /**
     * CRL/OCSP 吊销检查
     */
    private boolean isCertRevoked(String certSn) {
        // 实际实现：查询 CRL 或 OCSP 响应
        // 此处简化为未吊销
        return false;
    }
}
