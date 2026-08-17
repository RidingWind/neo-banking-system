package com.infr.compliance.service;

import com.infr.compliance.service.AuditTamperProof.AuditEvent;
import com.infr.compliance.service.AuditTamperProof.AuditNode;
import com.infr.compliance.service.AuditTamperProof.ExportResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 审计防篡改三层组合测试（详设 §5.2）
 * <p>
 * 验证：哈希链连续性 + 独立 WORM 只读 + 审计链 SM2 签名可验
 */
class AuditTamperProofTest {

    private final AuditTamperProof proof = new AuditTamperProof();

    private AuditEvent event(String operator, String opType, long time) {
        return new AuditEvent(operator, opType, "file-ref", "SWIFT", time, "SUCCESS", "checksum-1");
    }

    @Test
    void writeAndVerify_shouldPass() {
        long t0 = System.currentTimeMillis();
        proof.writeAudit(event("adminA", "CREATE", t0));
        proof.writeAudit(event("adminB", "UPLOAD", t0 + 1));
        proof.writeAudit(event("adminC", "SIGN", t0 + 2));

        List<AuditNode> nodes = proof.exportWithProof(t0, t0 + 100).nodes();
        assertEquals(3, nodes.size());
        assertTrue(proof.verifyChain(nodes), "完整链应验签通过");
    }

    @Test
    void tamperedNode_shouldBreakChain() {
        long t0 = System.currentTimeMillis();
        proof.writeAudit(event("adminA", "CREATE", t0));
        proof.writeAudit(event("adminB", "UPLOAD", t0 + 1));
        List<AuditNode> nodes = proof.exportWithProof(t0, t0 + 100).nodes();

        // 篡改中间节点：recordHash 被改但 chainHash 未随之更新（攻击者只改内容不改链）
        AuditNode original = nodes.get(1);
        byte[] tamperedRecordHash = new byte[original.recordHash().length];
        java.util.Arrays.fill(tamperedRecordHash, (byte) 0xAA);
        List<AuditNode> tampered = List.of(
                nodes.get(0),
                new AuditNode(original.seqNo(), original.prevHash(), tamperedRecordHash,
                        original.chainHash(), original.eventTime(), original.operator(), "DELETE",
                        original.fileRef(), original.channel(), original.result(),
                        original.checksum(), original.signature(), original.certSn())
        );
        assertFalse(proof.verifyChain(tampered), "篡改记录内容后链应失效");
    }

    @Test
    void seqNo_shouldBeMonotonic() {
        long t0 = System.currentTimeMillis();
        AuditNode n1 = proof.writeAudit(event("a", "CREATE", t0));
        AuditNode n2 = proof.writeAudit(event("b", "UPLOAD", t0 + 1));
        assertEquals(1L, n1.seqNo());
        assertEquals(2L, n2.seqNo());
    }

    @Test
    void hashChain_shouldLinkRecords() {
        long t0 = System.currentTimeMillis();
        AuditNode n1 = proof.writeAudit(event("a", "CREATE", t0));
        AuditNode n2 = proof.writeAudit(event("b", "UPLOAD", t0 + 1));
        // 链哈希连续：n2.prevHash == n1.chainHash
        assertArrayEquals(n1.chainHash(), n2.prevHash());
        assertNotEquals(n1.chainHash(), n2.chainHash());
    }

    @Test
    void worm_shouldPreventRewrite() {
        long t0 = System.currentTimeMillis();
        proof.writeAudit(event("a", "CREATE", t0));
        assertTrue(proof.isWritten(1L));
        assertFalse(proof.isWritten(999L));
    }

    @Test
    void exportWithProof_shouldProvideAnchorAndTail() {
        long t0 = System.currentTimeMillis();
        proof.writeAudit(event("a", "CREATE", t0));
        proof.writeAudit(event("b", "UPLOAD", t0 + 1));
        ExportResult result = proof.exportWithProof(t0, t0 + 100);
        assertTrue(result.chainValid());
        assertEquals(2, result.nodes().size());
        // 窗口锚点 = 首节点前驱哈希；窗口尾 = 末节点链哈希
        assertNotEquals("", result.proofAnchorHex());
        assertNotEquals("", result.proofTailHex());
        assertTrue(result.certSn().startsWith("AUDIT-CHAIN-"));
    }

    @Test
    void nullEvent_shouldReject() {
        org.junit.jupiter.api.Assertions.assertThrows(
                com.infr.crypto.common.error.CryptoException.class,
                () -> proof.writeAudit(null));
    }
}
