package com.infr.audit.sign.service;

import com.infr.crypto.common.audit.HashChain;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.hsm.HsmGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.ASN1Sequence;
import org.bouncycastle.asn1.DERSequence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;

/**
 * 审计签名核心服务（详设 §6.1, §6.2）
 * <p>
 * 职责：
 * <ul>
 *   <li>{@link #kmsSm2Sign} — 审计记录摘要 SM2 签名（私钥仅存 HSM，签名运算在 HSM 内完成）</li>
 *   <li>{@link #verifyChain} — 整链验签（委托 {@link ChainVerifyService}）</li>
 * </ul>
 * 安全约束：
 * <ul>
 *   <li>审计 SM2 私钥永不离开 HSM，签名运算在 HSM 内完成（REQ-AUDIT-1）</li>
 *   <li>整链验签失败 → 判定链不可信 → 触发 P0 告警</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditSignServiceImpl {

    private final HsmGateway hsmGateway;
    private final ChainVerifyService chainVerifyService;

    @Value("${audit.sign.hsm-key-handle:audit-sm2-sign-key}")
    private String auditSignKeyHandle;

    @Value("${audit.sign.chain-verify-alert-level:P0}")
    private String chainVerifyAlertLevel;

    /**
     * KMS SM2 签名 — 审计记录摘要签名（§6.1）
     * <p>
     * 审计 SM2 私钥仅存 HSM，签名运算在 HSM 内完成。
     *
     * @param messageHash 审计记录摘要（SM3 hash，32 字节）
     * @param keyId       逻辑密钥标识
     * @param keyVersion  密钥版本号
     * @return 签名结果（含 signature + certSn + r + s + auditRef）
     */
    public SignResult kmsSm2Sign(byte[] messageHash, String keyId, String keyVersion) {
        if (messageHash == null || messageHash.length != 32) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "messageHash 必须为 32 字节 SM3 摘要");
        }

        log.info("审计签名请求: keyId={}, keyVersion={}", keyId, keyVersion);

        try {
            // 签名运算在 HSM 内完成，私钥永不出硬件
            byte[] signature = hsmGateway.sign(auditSignKeyHandle, messageHash);

            // 解析 SM2 签名的 R/S 分量（DER 编码 → r, s）
            byte[][] rs = parseSm2Signature(signature);
            byte[] r = rs[0];
            byte[] s = rs[1];

            // 生成审计引用号
            String auditRef = generateAuditRef();

            // certSn 从密钥版本信息获取（此处使用 keyVersion 作为 certSn 映射）
            String certSn = keyVersion != null ? keyVersion : "default-cert-sn";

            log.info("审计签名完成: keyId={}, auditRef={}", keyId, auditRef);

            return SignResult.builder()
                    .signature(signature)
                    .certSn(certSn)
                    .r(r)
                    .s(s)
                    .auditRef(auditRef)
                    .build();

        } catch (CryptoException e) {
            throw e;
        } catch (Exception e) {
            log.error("审计签名失败: keyId={}, keyVersion={}", keyId, keyVersion, e);
            throw new CryptoException(ErrorCode.AUDIT_SIGN_FAILED,
                    "keyId=" + keyId + ", keyVersion=" + keyVersion, e);
        }
    }

    /**
     * 整链验签（§6.2）
     * <p>
     * 步骤：
     * <ol>
     *   <li>重算哈希比对前节点哈希</li>
     *   <li>逐节点用对应版本公钥验签</li>
     *   <li>校验证书链 + CRL/OCSP</li>
     * </ol>
     * 整链验签失败 → 判定链不可信 → P0 告警
     *
     * @param nodes 审计链节点列表（按 seqNo 升序）
     * @return true=链可信，false=链不可信
     */
    public boolean verifyChain(List<HashChain.ChainNode> nodes) {
        log.info("整链验签请求: nodeCount={}", nodes != null ? nodes.size() : 0);

        boolean verified = chainVerifyService.verify(nodes);

        if (!verified) {
            log.error("整链验签失败 → 判定链不可信 → 触发 {} 告警", chainVerifyAlertLevel);
            // P0 告警：链不可信是最高级别安全事件
            triggerP0Alert(nodes);
        } else {
            log.info("整链验签通过: nodeCount={}", nodes != null ? nodes.size() : 0);
        }

        return verified;
    }

    /**
     * 触发 P0 告警
     */
    private void triggerP0Alert(List<HashChain.ChainNode> nodes) {
        long brokenSeq = HashChain.findFirstBrokenSeq(nodes);
        log.error("[P0-ALERT] 审计链不可信! brokenSeqNo={}, alertLevel={}, nodeCount={}",
                brokenSeq, chainVerifyAlertLevel, nodes != null ? nodes.size() : 0);
        // 实际实现中：发送告警到 Prometheus Alertmanager / 钉钉 / 短信
    }

    /**
     * 解析 SM2 DER 签名为 R/S 分量
     */
    private byte[][] parseSm2Signature(byte[] derSignature) {
        try (ASN1InputStream asn1In = new ASN1InputStream(derSignature)) {
            ASN1Sequence seq = (ASN1Sequence) asn1In.readObject();
            BigInteger r = ASN1Integer.getInstance(seq.getObjectAt(0)).getValue();
            BigInteger s = ASN1Integer.getInstance(seq.getObjectAt(1)).getValue();
            return new byte[][]{
                    r.toByteArray(),
                    s.toByteArray()
            };
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.SIGN_VERIFY_FAILED, "SM2 签名解析失败", e);
        }
    }

    /**
     * 生成审计引用号
     */
    private String generateAuditRef() {
        return "AUD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
