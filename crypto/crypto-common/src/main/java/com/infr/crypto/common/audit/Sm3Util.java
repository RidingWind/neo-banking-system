package com.infr.crypto.common.audit;

import org.bouncycastle.crypto.digests.SM3Digest;

import java.nio.charset.StandardCharsets;

/**
 * SM3 哈希工具（国密摘要算法）
 * <p>
 * 用于审计哈希链、Merkle 树、信封摘要等。
 */
public final class Sm3Util {

    private Sm3Util() {
    }

    /**
     * 计算 SM3 摘要
     *
     * @param data 原始数据
     * @return 32 字节摘要
     */
    public static byte[] hash(byte[] data) {
        SM3Digest digest = new SM3Digest();
        digest.update(data, 0, data.length);
        byte[] result = new byte[digest.getDigestSize()];
        digest.doFinal(result, 0);
        return result;
    }

    /**
     * 拼接多段数据后计算 SM3 摘要
     */
    public static byte[] hash(byte[]... parts) {
        SM3Digest digest = new SM3Digest();
        for (byte[] part : parts) {
            if (part != null) {
                digest.update(part, 0, part.length);
            }
        }
        byte[] result = new byte[digest.getDigestSize()];
        digest.doFinal(result, 0);
        return result;
    }

    /**
     * 对字符串计算 SM3 摘要
     */
    public static byte[] hash(String data) {
        return hash(data.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 转为十六进制字符串
     */
    public static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    /**
     * 从十六进制字符串解析
     */
    public static byte[] fromHex(String hex) {
        byte[] result = new byte[hex.length() / 2];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return result;
    }
}
