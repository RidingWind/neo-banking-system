package com.infr.fs.common.merkle;

import com.infr.fs.common.hashchain.Sm3Util;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Merkle 树测试（FS 详设 §4.3, A-4）
 */
class MerkleTreeTest {

    @Test
    void build_singleLeaf_rootEqualsLeafHash() {
        byte[] leaf = Sm3Util.hash("leaf1");
        MerkleTree tree = MerkleTree.build(List.of(leaf));

        assertThat(tree.getRoot()).isEqualTo(leaf);
        assertThat(tree.getLeafCount()).isEqualTo(1);
    }

    @Test
    void build_twoLeaves_rootIsHashOfBoth() {
        byte[] leaf1 = Sm3Util.hash("leaf1");
        byte[] leaf2 = Sm3Util.hash("leaf2");
        MerkleTree tree = MerkleTree.build(List.of(leaf1, leaf2));

        byte[] expectedRoot = Sm3Util.hash(leaf1, leaf2);
        assertThat(tree.getRoot()).isEqualTo(expectedRoot);
    }

    @Test
    void build_oddLeaves_lastLeafDuplicated() {
        byte[] leaf1 = Sm3Util.hash("a");
        byte[] leaf2 = Sm3Util.hash("b");
        byte[] leaf3 = Sm3Util.hash("c");
        MerkleTree tree = MerkleTree.build(List.of(leaf1, leaf2, leaf3));

        // 3 个叶子 → leaf3 复制凑偶数
        // level1: hash(a,b), hash(c,c)
        // root: hash(hash(a,b), hash(c,c))
        byte[] expected = Sm3Util.hash(
                Sm3Util.hash(leaf1, leaf2),
                Sm3Util.hash(leaf3, leaf3)
        );
        assertThat(tree.getRoot()).isEqualTo(expected);
    }

    @Test
    void proof_shouldVerifyCorrectly() {
        byte[] leaf1 = Sm3Util.hash("a");
        byte[] leaf2 = Sm3Util.hash("b");
        byte[] leaf3 = Sm3Util.hash("c");
        byte[] leaf4 = Sm3Util.hash("d");
        MerkleTree tree = MerkleTree.build(List.of(leaf1, leaf2, leaf3, leaf4));

        // 获取 leaf2 的证明并验证
        List<MerkleTree.MerkleProof> proof = tree.getProof(1);
        boolean valid = MerkleTree.verifyLeaf(leaf2, proof, tree.getRoot(), 1);
        assertThat(valid).isTrue();
    }

    @Test
    void proof_tamperedLeaf_shouldFail() {
        byte[] leaf1 = Sm3Util.hash("a");
        byte[] leaf2 = Sm3Util.hash("b");
        byte[] leaf3 = Sm3Util.hash("c");
        byte[] leaf4 = Sm3Util.hash("d");
        MerkleTree tree = MerkleTree.build(List.of(leaf1, leaf2, leaf3, leaf4));

        // 用错误的 leaf 验证
        byte[] fakeLeaf = Sm3Util.hash("tampered");
        List<MerkleTree.MerkleProof> proof = tree.getProof(1);
        boolean valid = MerkleTree.verifyLeaf(fakeLeaf, proof, tree.getRoot(), 1);
        assertThat(valid).isFalse();
    }

    @Test
    void build_largeBatch_rootDeterministic() {
        List<byte[]> leaves = Arrays.asList(
                Sm3Util.hash("1"), Sm3Util.hash("2"), Sm3Util.hash("3"), Sm3Util.hash("4"),
                Sm3Util.hash("5"), Sm3Util.hash("6"), Sm3Util.hash("7"), Sm3Util.hash("8")
        );
        MerkleTree tree1 = MerkleTree.build(leaves);
        MerkleTree tree2 = MerkleTree.build(leaves);

        assertThat(tree1.getRoot()).isEqualTo(tree2.getRoot());
        assertThat(tree1.getLeafCount()).isEqualTo(8);
    }
}
