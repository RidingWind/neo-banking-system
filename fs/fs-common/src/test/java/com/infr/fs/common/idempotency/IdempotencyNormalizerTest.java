package com.infr.fs.common.idempotency;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 幂等归一化测试（FS 详设 §4.2）
 */
class IdempotencyNormalizerTest {

    @Test
    void generateKey_sameInput_shouldProduceSameKey() {
        String key1 = IdempotencyNormalizer.generateKey("SystemA", "SN001", "file.txt", "/data/target");
        String key2 = IdempotencyNormalizer.generateKey("SystemA", "SN001", "file.txt", "/data/target");
        assertThat(key1).isEqualTo(key2);
    }

    @Test
    void generateKey_differentBizSerialNo_shouldProduceDifferentKey() {
        // bizSerialNo 原样保留（区分大小写）
        String key1 = IdempotencyNormalizer.generateKey("SystemA", "SN001", "file.txt", "/data/target");
        String key2 = IdempotencyNormalizer.generateKey("SystemA", "sn001", "file.txt", "/data/target");
        assertThat(key1).isNotEqualTo(key2);
    }

    @Test
    void generateKey_caseInsensitiveFields_shouldNormalize() {
        // bizSystem / fileName / targetPath 归一化（转小写）
        String key1 = IdempotencyNormalizer.generateKey("SystemA", "SN001", "File.TXT", "/Data/Target");
        String key2 = IdempotencyNormalizer.generateKey("systema", "SN001", "file.txt", "/data/target");
        assertThat(key1).isEqualTo(key2);
    }

    @Test
    void generateKey_trimWhitespace_shouldNormalize() {
        String key1 = IdempotencyNormalizer.generateKey("  SystemA  ", "SN001", "  file.txt  ", "  /data/target  ");
        String key2 = IdempotencyNormalizer.generateKey("SystemA", "SN001", "file.txt", "/data/target");
        assertThat(key1).isEqualTo(key2);
    }

    @Test
    void generateKey_nfcNormalization_shouldNormalize() {
        // NFC 规范化测试
        String nfc = "é";        // NFC 形式
        String nfd = "e\u0301";  // NFD 形式
        String key1 = IdempotencyNormalizer.generateKey(nfc, "SN", "f", "/p");
        String key2 = IdempotencyNormalizer.generateKey(nfd, "SN", "f", "/p");
        assertThat(key1).isEqualTo(key2);
    }

    @Test
    void generateKey_differentPath_shouldProduceDifferentKey() {
        String key1 = IdempotencyNormalizer.generateKey("SystemA", "SN001", "file.txt", "/data/target1");
        String key2 = IdempotencyNormalizer.generateKey("SystemA", "SN001", "file.txt", "/data/target2");
        assertThat(key1).isNotEqualTo(key2);
    }
}
