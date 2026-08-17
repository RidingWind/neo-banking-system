package com.infr.crypto.common.util;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.UUID;

/**
 * 字节工具类
 */
public final class Bytes {

    private Bytes() {
    }

    /**
     * 生成 64 字符的 UUID（无连字符）
     */
    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * Base64 编码
     */
    public static String base64Encode(byte[] data) {
        return Base64.getEncoder().encodeToString(data);
    }

    /**
     * Base64 解码
     */
    public static byte[] base64Decode(String data) {
        return Base64.getDecoder().decode(data);
    }

    /**
     * URL 安全的 Base64 编码
     */
    public static String base64UrlEncode(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    /**
     * long 转大端字节
     */
    public static byte[] longToBytes(long v) {
        ByteBuffer buf = ByteBuffer.allocate(Long.BYTES);
        buf.putLong(v);
        return buf.array();
    }

    /**
     * int 转大端字节
     */
    public static byte[] intToBytes(int v) {
        ByteBuffer buf = ByteBuffer.allocate(Integer.BYTES);
        buf.putInt(v);
        return buf.array();
    }

    /**
     * 合并多段字节数组
     */
    public static byte[] concat(byte[]... arrays) {
        int total = 0;
        for (byte[] a : arrays) {
            if (a != null) total += a.length;
        }
        byte[] result = new byte[total];
        int offset = 0;
        for (byte[] a : arrays) {
            if (a != null) {
                System.arraycopy(a, 0, result, offset, a.length);
                offset += a.length;
            }
        }
        return result;
    }

    /**
     * 比较两段字节是否相等（恒定时间，防时序攻击）
     */
    public static boolean constantTimeEquals(byte[] a, byte[] b) {
        if (a == null || b == null) return a == b;
        if (a.length != b.length) return false;
        int diff = 0;
        for (int i = 0; i < a.length; i++) {
            diff |= a[i] ^ b[i];
        }
        return diff == 0;
    }

    /**
     * 清零字节数组（用于敏感数据内存清除）
     */
    public static void zero(byte[] data) {
        if (data != null) {
            java.util.Arrays.fill(data, (byte) 0);
        }
    }

    /**
     * 十六进制编码
     */
    public static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    /**
     * 十六进制解码
     */
    public static byte[] fromHex(String hex) {
        byte[] result = new byte[hex.length() / 2];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return result;
    }
}
