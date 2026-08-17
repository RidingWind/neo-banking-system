package com.infr.fs.common.hashchain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.*;

/**
 * 审计哈希链测试（FS 详设 §4.3）
 */
class AuditHashChainTest {

    @Test
    void computeChainHash_shouldLinkCorrectly() {
        byte[] recordHash1 = Sm3Util.hash("record1");
        byte[] recordHash2 = Sm3Util.hash("record2");

        byte[] genesis = new byte[32];
        byte[] chainHash1 = AuditHashChain.computeChainHash(genesis, recordHash1, 1, 1000L);
        byte[] chainHash2 = AuditHashChain.computeChainHash(chainHash1, recordHash2, 2, 2000L);

        assertThat(chainHash1).hasSize(32);
        assertThat(chainHash2).hasSize(32);
        assertThat(chainHash1).isNotEqualTo(chainHash2);
    }

    @Test
    void verifyChain_validChain_shouldReturnTrue() {
        byte[] prevHash = new byte[32];
        AuditHashChain.AuditChainNode[] nodes = new AuditHashChain.AuditChainNode[3];

        for (int i = 0; i < 3; i++) {
            byte[] recordHash = Sm3Util.hash("record-" + i);
            long seqNo = i + 1;
            long eventTime = 1000L * (i + 1);
            byte[] chainHash = AuditHashChain.computeChainHash(prevHash, recordHash, seqNo, eventTime);
            nodes[i] = new AuditHashChain.AuditChainNode(seqNo, prevHash, recordHash, chainHash, eventTime, null, null);
            prevHash = chainHash;
        }

        assertThat(AuditHashChain.verifyChain(Arrays.asList(nodes))).isTrue();
    }

    @Test
    void verifyChain_tamperedNode_shouldReturnFalse() {
        byte[] prevHash = new byte[32];
        AuditHashChain.AuditChainNode[] nodes = new AuditHashChain.AuditChainNode[3];

        for (int i = 0; i < 3; i++) {
            byte[] recordHash = Sm3Util.hash("record-" + i);
            long seqNo = i + 1;
            long eventTime = 1000L * (i + 1);
            byte[] chainHash = AuditHashChain.computeChainHash(prevHash, recordHash, seqNo, eventTime);
            nodes[i] = new AuditHashChain.AuditChainNode(seqNo, prevHash, recordHash, chainHash, eventTime, null, null);
            prevHash = chainHash;
        }

        // 篡改第二个节点
        nodes[1] = new AuditHashChain.AuditChainNode(
                nodes[1].seqNo(), nodes[1].prevHash(), nodes[1].recordHash(),
                Sm3Util.hash("tampered"), nodes[1].eventTime(), null, null);

        assertThat(AuditHashChain.verifyChain(Arrays.asList(nodes))).isFalse();
        assertThat(AuditHashChain.findFirstBrokenSeq(Arrays.asList(nodes))).isEqualTo(2L);
    }
}
