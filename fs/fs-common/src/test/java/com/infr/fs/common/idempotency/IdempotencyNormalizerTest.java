package com.infr.fs.common.idempotency;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 幂等键归一化测试（FS 详设 §4.2）。
 * 对应测试案例：FS-TC-001/002/003/004。
 */
class IdempotencyNormalizerTest {

    @Test
    void normalize_shouldStripAndLowerCase() {
        assertThat(IdempotencyNormalizer.normalize("  ABC  ")).isEqualTo("abc");
        assertThat(IdempotencyNormalizer.normalize("File.TXT")).isEqualTo("file.txt");
    }

    @Test
    void normalize_null_returnsEmpty() {
        assertThat(IdempotencyNormalizer.normalize(null)).isEqualTo("");
    }

    @Test
    void generateKey_caseAndWhitespaceNormalized_keysEqual() {
        String k1 = IdempotencyNormalizer.generateKey("  SysA ", "SN001", " FILE.zip ", " /a/b ");
        String k2 = IdempotencyNormalizer.generateKey("sysa", "SN001", "file.zip", "/a/b");
        assertThat(k1).isEqualTo(k2);
    }

    @Test
    void generateKey_bizSerialNoCaseSensitive_keysDiffer() {
        String k1 = IdempotencyNormalizer.generateKey("sys", "sn001", "f", "p");
        String k2 = IdempotencyNormalizer.generateKey("sys", "SN001", "f", "p");
        // bizSerialNo 原样保留，大小写不同 → 幂等键不同
        assertThat(k1).isNotEqualTo(k2);
    }

    /**
     * 缺陷 D-F-001 复现：归一化键以 "|" 连接，但字段值若含 "|" 会产生键碰撞。
     * generateKey("a","b|c","d","e") 与 generateKey("a|b","c","d","e") 拼接结果相同。
     */
    @Test
    void generateKey_delimiterInField_causesCollision_D_F_001() {
        String k1 = IdempotencyNormalizer.generateKey("a", "b|c", "d", "e");
        String k2 = IdempotencyNormalizer.generateKey("a|b", "c", "d", "e");
        // 现状：两不同请求产生相同幂等键 → 碰撞（误判重复）
        assertThat(k1)
                .as("缺陷 D-F-001：分隔符 | 注入导致幂等键碰撞")
                .isEqualTo(k2);
    }

    @Test
    void generateKey_consistentFormat() {
        String k = IdempotencyNormalizer.generateKey("sys", "sn", "file", "path");
        assertThat(k).isEqualTo("sys|sn|file|path");
    }
}
