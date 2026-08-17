package com.infr.crypto.common.hsm;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Nonce 重用检测器测试（详设 §2.4 防重用）
 */
class NonceReuseDetectorTest {

    private final NonceReuseDetector detector = new NonceReuseDetector();

    @Test
    void firstUse_shouldRegister() {
        assertTrue(detector.checkAndRegister("k1", "abc".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void sameNonceSameKey_shouldDetectReuse() {
        byte[] nonce = "abc".getBytes(StandardCharsets.UTF_8);
        assertTrue(detector.checkAndRegister("k1", nonce));
        // 重用
        assertFalse(detector.checkAndRegister("k1", nonce));
    }

    @Test
    void sameNonceDifferentKey_shouldBeAllowed() {
        byte[] nonce = "abc".getBytes(StandardCharsets.UTF_8);
        assertTrue(detector.checkAndRegister("k1", nonce));
        // 不同 keyId 允许相同 nonce
        assertTrue(detector.checkAndRegister("k2", nonce));
    }

    @Test
    void clearKey_shouldResetWindow() {
        byte[] nonce = "abc".getBytes(StandardCharsets.UTF_8);
        assertTrue(detector.checkAndRegister("k1", nonce));
        assertFalse(detector.checkAndRegister("k1", nonce));
        // 密钥销毁后清窗，同 nonce 可再登记
        detector.clear("k1");
        assertTrue(detector.checkAndRegister("k1", nonce));
    }

    @Test
    void clearAll_shouldResetAllKeys() {
        byte[] n1 = "a".getBytes(StandardCharsets.UTF_8);
        byte[] n2 = "b".getBytes(StandardCharsets.UTF_8);
        detector.checkAndRegister("k1", n1);
        detector.checkAndRegister("k2", n2);
        assertFalse(detector.checkAndRegister("k1", n1));
        assertFalse(detector.checkAndRegister("k2", n2));
        detector.clearAll();
        assertTrue(detector.checkAndRegister("k1", n1));
        assertTrue(detector.checkAndRegister("k2", n2));
    }

    @Test
    void arbitraryBytes_shouldSupportBinaryNonce() {
        byte[] nonce = new byte[96 / 8];
        for (int i = 0; i < nonce.length; i++) {
            nonce[i] = (byte) (i * 7);
        }
        assertTrue(detector.checkAndRegister("k1", nonce));
        assertFalse(detector.checkAndRegister("k1", nonce));
    }
}
