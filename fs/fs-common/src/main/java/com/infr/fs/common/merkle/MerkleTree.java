package com.infr.fs.common.merkle;

import com.infr.fs.common.hashchain.Sm3Util;

import java.util.ArrayList;
import java.util.List;

/**
 * Merkle 树实现（FS 详设 §4.3, A-4）
 * <p>
 * 用于审计链批量签名：每批 BATCH=1000 条，构建 Merkle 树，仅对根做 1 次 HSM SM2 签名。
 * <p>
 * 构建规则：
 * <ul>
 *   <li>叶子节点 = chainHash</li>
 *   <li>内部节点 = SM3(leftChild ‖ rightChild)</li>
 *   <li>奇数个子节点时，最后一个节点复制一份凑偶数</li>
 * </ul>
 */
public final class MerkleTree {

    /** Merkle 根 */
    private final byte[] root;
    /** 所有节点（含叶子层和内部层），用于验证路径 */
    private final List<byte[]> nodes;
    /** 叶子节点数 */
    private final int leafCount;

    private MerkleTree(byte[] root, List<byte[]> nodes, int leafCount) {
        this.root = root;
        this.nodes = nodes;
        this.leafCount = leafCount;
    }

    /**
     * 构建 Merkle 树
     *
     * @param leaves 叶子节点的哈希值列表（chainHash）
     * @return MerkleTree 实例
     */
    public static MerkleTree build(List<byte[]> leaves) {
        if (leaves == null || leaves.isEmpty()) {
            throw new IllegalArgumentException("leaves cannot be empty");
        }

        List<byte[]> allNodes = new ArrayList<>();
        List<byte[]> currentLevel = new ArrayList<>(leaves);
        allNodes.addAll(currentLevel);

        while (currentLevel.size() > 1) {
            List<byte[]> nextLevel = new ArrayList<>();
            for (int i = 0; i < currentLevel.size(); i += 2) {
                byte[] left = currentLevel.get(i);
                byte[] right = (i + 1 < currentLevel.size()) ? currentLevel.get(i + 1) : left; // 奇数复制
                byte[] parent = Sm3Util.hash(left, right);
                nextLevel.add(parent);
                allNodes.add(parent);
            }
            currentLevel = nextLevel;
        }

        return new MerkleTree(currentLevel.get(0), allNodes, leaves.size());
    }

    /**
     * 获取 Merkle 根
     */
    public byte[] getRoot() {
        return root;
    }

    /**
     * 获取 Merkle 根的 SM3 摘要（用于 HSM 签名输入）
     */
    public byte[] getRootHash() {
        return Sm3Util.hash(root);
    }

    /**
     * 获取叶子节点数
     */
    public int getLeafCount() {
        return leafCount;
    }

    /**
     * 验证某叶子节点是否属于此 Merkle 树
     *
     * @param leafHash  叶子节点哈希
     * @param proof     Merkle 证明路径（兄弟节点哈希列表）
     * @param index     叶子在原始列表中的位置
     * @return 是否验证通过
     */
    public static boolean verifyLeaf(byte[] leafHash, List<MerkleProof> proof, byte[] root, int index) {
        byte[] current = leafHash;
        int currentIndex = index;
        for (MerkleProof p : proof) {
            byte[] sibling = p.siblingHash();
            if (currentIndex % 2 == 0) {
                // 当前是左子节点
                current = Sm3Util.hash(current, sibling);
            } else {
                // 当前是右子节点
                current = Sm3Util.hash(sibling, current);
            }
            currentIndex /= 2;
        }
        return java.util.Arrays.equals(current, root);
    }

    /**
     * 获取指定叶子的 Merkle 证明路径
     */
    public List<MerkleProof> getProof(int leafIndex) {
        if (leafIndex < 0 || leafIndex >= leafCount) {
            throw new IndexOutOfBoundsException("leafIndex out of range: " + leafIndex);
        }
        List<MerkleProof> proof = new ArrayList<>();
        int index = leafIndex;
        int levelStart = 0;
        int levelSize = leafCount;

        while (levelSize > 1) {
            int siblingIndex = (index % 2 == 0) ? index + 1 : index - 1;
            if (siblingIndex >= levelSize) {
                siblingIndex = index; // 奇数复制
            }
            byte[] sibling = nodes.get(levelStart + siblingIndex);
            proof.add(new MerkleProof(sibling, index % 2 == 0));
            index /= 2;
            levelStart += levelSize;
            levelSize = (levelSize + 1) / 2;
        }
        return proof;
    }

    /**
     * Merkle 证明节点
     *
     * @param siblingHash 兄弟节点哈希
     * @param isLeft       当前节点是否为左子节点
     */
    public record MerkleProof(byte[] siblingHash, boolean isLeft) {
    }
}
