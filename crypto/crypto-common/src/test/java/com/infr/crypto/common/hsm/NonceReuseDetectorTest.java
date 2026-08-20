package com.infr.crypto.common.hsm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nonce 防重用检测器测试（详设 §2.4）。
 * 对应测试案例：CRYPT-TC-027/028/030/031。
 */
class NonceReuseDetectorTest {

    @Test
    void checkAndRegister_firstTime_returnsTrue() {
        NonceReuseDetector detector = new NonceReuseDetector();
        assertThat(detector.checkAndRegister("k1", new byte[]{1, 2, 3})).isTrue();
    }

    @Test
    void checkAndRegister_reuse_returnsFalse() {
        NonceReuseDetector detector = new NonceReuseDetector();
        byte[] nonce = new byte[]{9, 9, 9};
        assertThat(detector.checkAndRegister("k1", nonce)).isTrue();
        assertThat(detector.checkAndRegister("k1", nonce)).isFalse();
    }

    @Test
    void checkAndRegister_sameNonceDifferentKey_bothAllowed() {
        NonceReuseDetector detector = new NonceReuseDetector();
        byte[] nonce = new byte[]{1, 0, 0};
        assertThat(detector.checkAndRegister("k1", nonce)).isTrue();
        // 不同 keyId，相同 nonce 应允许
        assertThat(detector.checkAndRegister("k2", nonce)).isTrue();
    }

    @Test
    void clear_shouldForgetNonces() {
        NonceReuseDetector detector = new NonceReuseDetector();
        byte[] nonce = new byte[]{5, 5, 5};
        assertThat(detector.checkAndRegister("k1", nonce)).isTrue();
        detector.clear("k1");
        // 清除后旧 nonce 不再视为重用（密钥销毁场景）
        assertThat(detector.checkAndRegister("k1", nonce)).isTrue();
    }

    @Test
    void clearAll_shouldForgetEverything() {
        NonceReuseDetector detector = new NonceReuseDetector();
        detector.checkAndRegister("k1", new byte[]{1});
        detector.checkAndRegister("k2", new byte[]{2});
        detector.clearAll();
        assertThat(detector.checkAndRegister("k1", new byte[]{1})).isTrue();
        assertThat(detector.checkAndRegister("k2", new byte[]{2})).isTrue();
    }

    /**
     * 缺陷 D-C-006 复现（已登记于缺陷清单）：NonceSet 容量超上限时整表 clear()，
     * 导致已用 Nonce 记忆丢失，重用漏检。
     * 注：MAX_NONCES_PER_KEY=1_000_000，触发需 100 万次写入，耗时较长，
     * 此处标注 @Disabled 以保持单测套件快速；缺陷已在 03-缺陷清单 D-C-006 记录。
     */
    @org.junit.jupiter.api.Disabled("容量超限漏检缺陷 D-C-006，需集成/性能测试环境验证（100万次写入）")
    @Test
    void capacityOverflow_clearsAndLosesReuseDetection_D_C_006() {
        NonceReuseDetector detector = new NonceReuseDetector();
        byte[] firstNonce = new byte[]{1};
        detector.checkAndRegister("k1", firstNonce);
        // 写入超过 100 万触发 clear
        for (int i = 0; i < 1_000_001; i++) {
            detector.checkAndRegister("k1", new byte[]{(byte) (i + 2)});
        }
        // 期望：firstNonce 仍应判重用(false)；现状：clear 后返回 true（漏检）
        assertThat(detector.checkAndRegister("k1", firstNonce))
                .as("缺陷 D-C-006：超容量 clear 后重用漏检")
                .isFalse();
    }
}
