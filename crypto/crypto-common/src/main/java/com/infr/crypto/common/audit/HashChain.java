package com.infr.crypto.common.audit;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 审计哈希链工具（详设 §5.2）
 * <p>
 * 每条审计日志含 prev_hash，篡改任一节点破坏链完整性。
 * <ul>
 *   <li>recordHash = SM3(canonical(operator, opType, file, channel, time, result, checksum))</li>
 *   <li>chainHash = SM3(prevHash ‖ recordHash ‖ seqNo ‖ eventTime)</li>
 * </ul>
 */
public final class HashChain {

    private HashChain() {
    }

    /**
     * 计算单条记录的 recordHash
     *
     * @param operator 操作人
     * @param opType   操作类型
     * @param fileRef  文件引用
     * @param channel  通道
     * @param eventTime 事件时间（毫秒时间戳）
     * @param result   结果
     * @param checksum 校验和
     * @return 32 字节 recordHash
     */
    public static byte[] computeRecordHash(String operator, String opType, String fileRef,
                                           String channel, long eventTime, String result, String checksum) {
        // 规范化：按固定顺序拼接，null 转空串
        String canonical = String.join("|",
                nullToEmpty(operator),
                nullToEmpty(opType),
                nullToEmpty(fileRef),
                nullToEmpty(channel),
                String.valueOf(eventTime),
                nullToEmpty(result),
                nullToEmpty(checksum));
        return Sm3Util.hash(canonical.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 计算链哈希 chainHash = SM3(prevHash ‖ recordHash ‖ seqNo ‖ eventTime)
     *
     * @param prevHash   前一节点的 chainHash（首节点为全 0）
     * @param recordHash 当前节点的 recordHash
     * @param seqNo      链内单调递增序号
     * @param eventTime  事件时间（毫秒时间戳）
     * @return 32 字节 chainHash
     */
    public static byte[] computeChainHash(byte[] prevHash, byte[] recordHash, long seqNo, long eventTime) {
        byte[] prev = prevHash != null ? prevHash : new byte[32];
        byte[] seqBytes = longToBytes(seqNo);
        byte[] timeBytes = longToBytes(eventTime);
        return Sm3Util.hash(prev, recordHash, seqBytes, timeBytes);
    }

    /**
     * 校验链连续性
     *
     * @param nodes 链节点列表（按 seqNo 升序）
     * @return true=链完整，false=存在断链
     */
    public static boolean verifyChain(List<ChainNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return true;
        }
        byte[] prevHash = nodes.get(0).prevHash();
        if (prevHash == null) {
            prevHash = new byte[32]; // 首节点 prevHash 为全 0
        }

        for (ChainNode node : nodes) {
            // 重算 chainHash 比对
            byte[] expected = computeChainHash(prevHash, node.recordHash(), node.seqNo(), node.eventTime());
            if (!java.util.Arrays.equals(expected, node.chainHash())) {
                return false;
            }
            prevHash = node.chainHash();
        }
        return true;
    }

    /**
     * 查找首个断链位置
     *
     * @return 断链的 seqNo，若链完整返回 -1
     */
    public static long findFirstBrokenSeq(List<ChainNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return -1;
        }
        byte[] prevHash = nodes.get(0).prevHash();
        if (prevHash == null) {
            prevHash = new byte[32];
        }
        for (ChainNode node : nodes) {
            byte[] expected = computeChainHash(prevHash, node.recordHash(), node.seqNo(), node.eventTime());
            if (!java.util.Arrays.equals(expected, node.chainHash())) {
                return node.seqNo();
            }
            prevHash = node.chainHash();
        }
        return -1;
    }

    private static String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private static byte[] longToBytes(long v) {
        byte[] result = new byte[8];
        for (int i = 7; i >= 0; i--) {
            result[i] = (byte) (v >>> (8 * (7 - i)));
        }
        return result;
    }

    /**
     * 链节点
     */
    public record ChainNode(
            long seqNo,
            byte[] prevHash,
            byte[] recordHash,
            byte[] chainHash,
            long eventTime,
            byte[] signature,
            String certSn
    ) {
    }
}
