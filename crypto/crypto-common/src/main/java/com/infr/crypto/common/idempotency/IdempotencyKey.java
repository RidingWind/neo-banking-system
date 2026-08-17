package com.infr.crypto.common.idempotency;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Base64;

/**
 * 幂等键工具（详设 §3.5, §9.3）
 * <p>
 * Idempotency-Key 请求头：重放不产生重复副作用。
 */
public final class IdempotencyKey {

    private IdempotencyKey() {
    }

    /**
     * 归一化字符串：NFC 规范化 + 去首尾空白 + 转小写
     */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        return Normalizer.normalize(input, Normalizer.Form.NFC)
                .strip()
                .toLowerCase();
    }

    /**
     * 生成幂等键（Base64 编码的 SHA-256 摘要）
     *
     * @param parts 参与计算的各部分（已归一化）
     * @return Base64 URL 安全编码的幂等键
     */
    public static String generate(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append("|");
            sb.append(parts[i] != null ? parts[i] : "");
        }
        byte[] hash;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            hash = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
    }

    /**
     * 生成幂等键（使用分隔符拼接归一化后的各部分）
     *
     * @param delimiter 分隔符
     * @param parts     参与计算的各部分（原样保留的不归一化）
     * @return 幂等键字符串
     */
    public static String generateWithDelimiter(String delimiter, String... parts) {
        return String.join(delimiter, parts);
    }
}
