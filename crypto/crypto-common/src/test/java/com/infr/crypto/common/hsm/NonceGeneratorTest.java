package com.infr.crypto.common.hsm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * NonceGenerator 测试（详设 §12.1 Nonce 唯一性）
 */
class NonceGeneratorTest {

    @Test
    void generate_shouldReturn12ByteNonce() {
        NonceGenerator gen = new NonceGenerator();
        byte[] nonce = gen.generate("key-1");

        assertThat(nonce).hasSize(NonceGenerator.NONCE_LENGTH);
    }

    @Test
    void generate_multipleInvocations_shouldBeUnique() {
        NonceGenerator gen = new NonceGenerator();
        int count = 10000;

        java.util.Set<String> nonces = new java.util.HashSet<>();
        for (int i = 0; i < count; i++) {
            byte[] nonce = gen.generate("key-1");
            nonces.add(java.util.Arrays.toString(nonce));
        }

        assertThat(nonces).hasSize(count); // 全部唯一
    }

    @Test
    void generate_counterShouldIncrement() {
        NonceGenerator gen = new NonceGenerator();
        long before = gen.currentCounter();

        gen.generate("key-1");
        gen.generate("key-1");

        assertThat(gen.currentCounter()).isEqualTo(before + 2);
    }

    @Test
    void generate_reuseDetectorShouldCatchCollision() {
        NonceReuseDetector detector = new NonceReuseDetector();
        // 手动登记一个 nonce
        byte[] nonce = new byte[]{0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1};
        boolean first = detector.checkAndRegister("key-1", nonce);
        boolean second = detector.checkAndRegister("key-1", nonce);

        assertThat(first).isTrue();  // 首次登记成功
        assertThat(second).isFalse(); // 重用被检测到
    }
}
