package com.infr.crypto.common.audit;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * 哈希链测试（详设 §12.1 审计防篡改）
 */
class HashChainTest {

    @Test
    void computeChainHash_shouldLinkCorrectly() {
        byte[] recordHash1 = Sm3Util.hash("record1");
        byte[] recordHash2 = Sm3Util.hash("record2");

        byte[] genesis = new byte[32]; // 首节点 prevHash 为全 0
        byte[] chainHash1 = HashChain.computeChainHash(genesis, recordHash1, 1, 1000L);
        byte[] chainHash2 = HashChain.computeChainHash(chainHash1, recordHash2, 2, 2000L);

        assertThat(chainHash1).hasSize(32);
        assertThat(chainHash2).hasSize(32);
        assertThat(chainHash1).isNotEqualTo(chainHash2);
    }

    @Test
    void verifyChain_validChain_shouldReturnTrue() {
        // 构建三条节点的链
        byte[] prevHash = new byte[32];
        HashChain.ChainNode[] nodes = new HashChain.ChainNode[3];

        for (int i = 0; i < 3; i++) {
            byte[] recordHash = Sm3Util.hash("record-" + i);
            long seqNo = i + 1;
            long eventTime = 1000L * (i + 1);
            byte[] chainHash = HashChain.computeChainHash(prevHash, recordHash, seqNo, eventTime);

            nodes[i] = new HashChain.ChainNode(seqNo, prevHash, recordHash, chainHash, eventTime, null, null);
            prevHash = chainHash;
        }

        boolean valid = HashChain.verifyChain(Arrays.asList(nodes));
        assertThat(valid).isTrue();
    }

    @Test
    void verifyChain_tamperedNode_shouldReturnFalse() {
        byte[] prevHash = new byte[32];
        HashChain.ChainNode[] nodes = new HashChain.ChainNode[3];

        for (int i = 0; i < 3; i++) {
            byte[] recordHash = Sm3Util.hash("record-" + i);
            long seqNo = i + 1;
            long eventTime = 1000L * (i + 1);
            byte[] chainHash = HashChain.computeChainHash(prevHash, recordHash, seqNo, eventTime);
            nodes[i] = new HashChain.ChainNode(seqNo, prevHash, recordHash, chainHash, eventTime, null, null);
            prevHash = chainHash;
        }

        // 篡改第二个节点的 chainHash
        nodes[1] = new HashChain.ChainNode(
                nodes[1].seqNo(), nodes[1].prevHash(), nodes[1].recordHash(),
                Sm3Util.hash("tampered"), nodes[1].eventTime(), null, null);

        boolean valid = HashChain.verifyChain(Arrays.asList(nodes));
        assertThat(valid).isFalse();
    }

    @Test
    void findFirstBrokenSeq_shouldReturnBrokenPosition() {
        byte[] prevHash = new byte[32];
        HashChain.ChainNode[] nodes = new HashChain.ChainNode[3];

        for (int i = 0; i < 3; i++) {
            byte[] recordHash = Sm3Util.hash("record-" + i);
            long seqNo = i + 1;
            long eventTime = 1000L * (i + 1);
            byte[] chainHash = HashChain.computeChainHash(prevHash, recordHash, seqNo, eventTime);
            nodes[i] = new HashChain.ChainNode(seqNo, prevHash, recordHash, chainHash, eventTime, null, null);
            prevHash = chainHash;
        }

        // 篡改第二个节点
        nodes[1] = new HashChain.ChainNode(
                nodes[1].seqNo(), nodes[1].prevHash(), nodes[1].recordHash(),
                Sm3Util.hash("tampered"), nodes[1].eventTime(), null, null);

        long broken = HashChain.findFirstBrokenSeq(Arrays.asList(nodes));
        assertThat(broken).isEqualTo(2L); // 第二个节点 seqNo=2 断链
    }

    @Test
    void verifyChain_emptyChain_shouldReturnTrue() {
        assertThat(HashChain.verifyChain(List.of())).isTrue();
    }
}
