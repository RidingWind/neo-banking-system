package com.infr.fs.common.hashchain;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 审计哈希链计算（FS 详设 §4.3）
 * <p>
 * 单条记录计算：
 * <pre>
 * recordHash = SM3( canonical(operator, opType, file, channel, time, result, checksum) )
 * chainHash  = SM3( prevHash ‖ recordHash ‖ seqNo ‖ eventTime )
 * </pre>
 */
public final class AuditHashChain {

    private AuditHashChain() {
    }

    /**
     * 计算单条记录的 recordHash
     */
    public static byte[] computeRecordHash(String operator, String opType, String fileRef,
                                           String channelId, long eventTime, String result, String checksum) {
        String canonical = String.join("|",
                nullToEmpty(operator),
                nullToEmpty(opType),
                nullToEmpty(fileRef),
                nullToEmpty(channelId),
                String.valueOf(eventTime),
                nullToEmpty(result),
                nullToEmpty(checksum));
        return Sm3Util.hash(canonical.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 计算链哈希 chainHash = SM3(prevHash ‖ recordHash ‖ seqNo ‖ eventTime)
     */
    public static byte[] computeChainHash(byte[] prevHash, byte[] recordHash, long seqNo, long eventTime) {
        byte[] prev = prevHash != null ? prevHash : new byte[32];
        byte[] seqBytes = longToBytes(seqNo);
        byte[] timeBytes = longToBytes(eventTime);
        return Sm3Util.hash(prev, recordHash, seqBytes, timeBytes);
    }

    /**
     * 校验链连续性
     */
    public static boolean verifyChain(List<AuditChainNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return true;
        }
        byte[] prevHash = nodes.get(0).prevHash();
        if (prevHash == null) {
            prevHash = new byte[32];
        }
        for (AuditChainNode node : nodes) {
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
     */
    public static long findFirstBrokenSeq(List<AuditChainNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return -1;
        }
        byte[] prevHash = nodes.get(0).prevHash();
        if (prevHash == null) {
            prevHash = new byte[32];
        }
        for (AuditChainNode node : nodes) {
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
     * 审计链节点
     */
    public record AuditChainNode(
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
