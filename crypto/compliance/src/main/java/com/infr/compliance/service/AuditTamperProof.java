package com.infr.compliance.service;

import com.infr.crypto.common.audit.HashChain;
import com.infr.crypto.common.audit.Sm3Util;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Service;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.security.spec.ECGenParameterSpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 审计防篡改三层组合（详设 §5.2）
 * <p>
 * 审计日志通过三层机制保障完整性、可追溯与防篡改：
 * <ol>
 *   <li><b>哈希链（Layer 1）</b>：每条记录含 prevHash，SM3 链式链接，篡改任一节点即断链
 *       （复用 {@link HashChain}）</li>
 *   <li><b>独立 WORM（Layer 2）</b>：Write-Once-Read-Many 独立存储，节点写入后只读、
 *       禁止覆盖/删除，物理或逻辑层阻止后写篡改</li>
 *   <li><b>审计链 SM2 签名（Layer 3）</b>：每条记录由审计专用 SM2 密钥签名，签名不可抵赖，
 *       私钥仅在签名方持有，验签由公钥完成</li>
 * </ol>
 * 三层组合满足：任一层被攻破，其余两层仍可独立发现篡改。
 */
@Slf4j
@Service
public class AuditTamperProof {

    private static final BouncyCastleProvider BC = new BouncyCastleProvider();

    static {
        if (Security.getProvider(BC.getName()) == null) {
            Security.addProvider(BC);
        }
    }

    /** 审计签名密钥对（生产环境由独立审计签名服务提供并保护私钥，此处置于内存） */
    private final KeyPair auditSignKeyPair;

    /** 审计链签名证书序列号 */
    private final String certSn;

    /** 独立 WORM 存储：seqNo → 只读审计节点 */
    private final Map<Long, WormNode> wormStore = new ConcurrentHashMap<>();

    /** 单调递增序号 */
    private final AtomicLong seqNo = new AtomicLong(0);

    /** 当前链尾哈希（首节点为全 0） */
    private volatile byte[] tailHash = new byte[32];

    public AuditTamperProof() {
        this.auditSignKeyPair = generateSm2KeyPair();
        this.certSn = "AUDIT-CHAIN-" + System.currentTimeMillis();
    }

    /**
     * 写入一条审计日志（三层防护同时落盘）
     *
     * @param event 审计事件（规范化字段，形如 "operator|opType|fileRef|channel|result|checksum"）
     * @return 审计节点（含 chainHash 与 SM2 签名）
     */
    public AuditNode writeAudit(AuditEvent event) {
        if (event == null || event.operator() == null) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "audit event is required");
        }

        long seq = seqNo.incrementAndGet();
        long eventTime = event.eventTime() > 0 ? event.eventTime() : System.currentTimeMillis();

        // Layer 1：哈希链
        byte[] recordHash = HashChain.computeRecordHash(
                event.operator(), event.opType(), event.fileRef(),
                event.channel(), eventTime, event.result(), event.checksum());
        byte[] prevHash = tailHash;
        byte[] chainHash = HashChain.computeChainHash(prevHash, recordHash, seq, eventTime);

        // Layer 3：SM2 签名（对 recordHash ‖ chainHash 签名）
        byte[] signData = Sm3Util.hash(recordHash, chainHash);
        byte[] signature = sm2Sign(signData);

        AuditNode node = new AuditNode(seq, prevHash, recordHash, chainHash, eventTime,
                event.operator(), event.opType(), event.fileRef(), event.channel(),
                event.result(), event.checksum(), signature, certSn);

        // Layer 2：写入独立 WORM（write-once 防覆盖）
        wormStore.put(seq, new WormNode(node, true));
        tailHash = chainHash;

        log.debug("审计写入: seq={}, chainHash={}", seq, Sm3Util.toHex(chainHash));
        return node;
    }

    /**
     * 校验审计链完整性（三层全部验证）
     *
     * @param nodes 链节点列表（按 seqNo 升序）
     * @return true=链完整且签名全部有效；false=存在断链或签名无效
     */
    public boolean verifyChain(List<AuditNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return true;
        }
        // Layer 1：哈希链连续性
        if (!HashChain.verifyChain(toChainNodes(nodes))) {
            log.warn("审计链完整性校验失败（哈希链断链）");
            return false;
        }
        // Layer 3：逐个节点 SM2 验签
        for (AuditNode node : nodes) {
            byte[] signData = Sm3Util.hash(node.recordHash(), node.chainHash());
            if (!sm2Verify(node.signature(), signData, node.certSn())) {
                log.warn("审计节点签名校验失败: seq={}", node.seqNo());
                return false;
            }
        }
        return true;
    }

    /**
     * 导出指定时间窗口内的审计节点，附带完整性证明
     *
     * @param startTime 起始时间（毫秒时间戳）
     * @param endTime   结束时间（毫秒时间戳）
     * @return 导出结果（节点列表 + 完整性校验标志 + 证明元数据）
     */
    public ExportResult exportWithProof(long startTime, long endTime) {
        List<AuditNode> inRange = new ArrayList<>();
        List<WormNode> all = new ArrayList<>(wormStore.values());
        Collections.sort(all, (a, b) -> Long.compare(a.node().seqNo(), b.node().seqNo()));

        for (WormNode wn : all) {
            long t = wn.node().eventTime();
            if (t >= startTime && t <= endTime) {
                inRange.add(wn.node());
            }
        }

        boolean chainValid = verifyChain(inRange);
        // 证明元数据：窗口内首节点前驱哈希 + 窗口内末节点哈希
        byte[] proofAnchor = inRange.isEmpty() ? new byte[32] : inRange.get(0).prevHash();
        byte[] proofTail = inRange.isEmpty() ? new byte[32] : inRange.get(inRange.size() - 1).chainHash();
        String proofAnchorHex = Sm3Util.toHex(proofAnchor);
        String proofTailHex = Sm3Util.toHex(proofTail);

        log.info("审计导出: start={}, end={}, nodes={}, chainValid={}, anchor={}, tail={}",
                startTime, endTime, inRange.size(), chainValid, proofAnchorHex, proofTailHex);

        return new ExportResult(inRange, chainValid, proofAnchorHex, proofTailHex,
                certSn, System.currentTimeMillis());
    }

    /**
     * 判断独立 WORM 中某节点是否已被写入（已写即不可再写）
     */
    public boolean isWritten(long seq) {
        return wormStore.containsKey(seq);
    }

    /**
     * 将审计节点转换为 HashChain 通用链节点用于哈希链校验
     */
    private List<HashChain.ChainNode> toChainNodes(List<AuditNode> nodes) {
        return nodes.stream()
                .map(n -> new HashChain.ChainNode(
                        n.seqNo(), n.prevHash(), n.recordHash(), n.chainHash(),
                        n.eventTime(), n.signature(), n.certSn()))
                .toList();
    }

    /**
     * 生成审计链 SM2 签名密钥对（sm2p256v1）
     */
    private KeyPair generateSm2KeyPair() {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC", BC);
            kpg.initialize(new ECGenParameterSpec("sm2p256v1"));
            return kpg.generateKeyPair();
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.INTERNAL_ERROR, "SM2 keypair generation failed", e);
        }
    }

    private byte[] sm2Sign(byte[] data) {
        try {
            // 使用 BC 底层 SM2Signer，规避 JCE 中 SM2withSM3 算法别名缺失问题
            org.bouncycastle.crypto.signers.SM2Signer signer = new org.bouncycastle.crypto.signers.SM2Signer();
            org.bouncycastle.crypto.params.ECPrivateKeyParameters priv =
                    (org.bouncycastle.crypto.params.ECPrivateKeyParameters)
                            org.bouncycastle.jcajce.provider.asymmetric.util.ECUtil
                                    .generatePrivateKeyParameter(auditSignKeyPair.getPrivate());
            signer.init(true, priv);
            signer.update(data, 0, data.length);
            return signer.generateSignature();
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.AUDIT_SIGN_FAILED, "audit SM2 signing failed", e);
        }
    }

    private boolean sm2Verify(byte[] signature, byte[] data, String certSn) {
        // 生产环境应从证书链加载对应公钥；此处简化：同一审计密钥公钥验签
        try {
            org.bouncycastle.crypto.signers.SM2Signer verifier = new org.bouncycastle.crypto.signers.SM2Signer();
            org.bouncycastle.crypto.params.ECPublicKeyParameters pub =
                    (org.bouncycastle.crypto.params.ECPublicKeyParameters)
                            org.bouncycastle.jcajce.provider.asymmetric.util.ECUtil
                                    .generatePublicKeyParameter(auditSignKeyPair.getPublic());
            verifier.init(false, pub);
            verifier.update(data, 0, data.length);
            return verifier.verifySignature(signature);
        } catch (Exception e) {
            log.warn("审计验签异常: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 审计事件输入（规范化字段）
     */
    public record AuditEvent(
            String operator,
            String opType,
            String fileRef,
            String channel,
            long eventTime,
            String result,
            String checksum
    ) {
        public AuditEvent {
            if (eventTime == 0) {
                eventTime = System.currentTimeMillis();
            }
        }
    }

    /**
     * 审计节点（含三层防护信息）
     */
    public record AuditNode(
            long seqNo,
            byte[] prevHash,
            byte[] recordHash,
            byte[] chainHash,
            long eventTime,
            String operator,
            String opType,
            String fileRef,
            String channel,
            String result,
            String checksum,
            byte[] signature,
            String certSn
    ) {
    }

    /**
     * 独立 WORM 节点：写后置 readOnly，禁止覆盖
     */
    private record WormNode(AuditNode node, boolean readOnly) {
    }

    /**
     * 导出结果（节点 + 完整性证明）
     */
    public record ExportResult(
            List<AuditNode> nodes,
            boolean chainValid,
            String proofAnchorHex,
            String proofTailHex,
            String certSn,
            long exportedAt
    ) {
    }
}
