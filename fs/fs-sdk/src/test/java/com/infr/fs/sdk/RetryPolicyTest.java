package com.infr.fs.sdk;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RetryPolicy 指数退避测试（FS 详设 §3.1）。
 */
class RetryPolicyTest {

    @Test
    void defaultBackoffCapsAtMax() {
        RetryPolicy p = RetryPolicy.builder().build();
        assertThat(p.getMaxRetries()).isEqualTo(3);
        assertThat(p.getInitialBackoffMs()).isEqualTo(1000L);
        assertThat(p.getMaxBackoffMs()).isEqualTo(30000L);
        assertThat(p.getBackoffMultiplier()).isEqualTo(2.0);

        assertThat(p.computeBackoffMs(0)).isEqualTo(1000L);
        assertThat(p.computeBackoffMs(1)).isEqualTo(2000L);
        assertThat(p.computeBackoffMs(2)).isEqualTo(4000L);
        // 封顶 30s
        assertThat(p.computeBackoffMs(10)).isEqualTo(30000L);
    }

    @Test
    void customConfigCapsAtMax() {
        RetryPolicy p = RetryPolicy.builder()
                .maxRetries(5)
                .initialBackoffMs(100)
                .maxBackoffMs(400)
                .backoffMultiplier(2.0)
                .build();
        assertThat(p.computeBackoffMs(0)).isEqualTo(100L);
        assertThat(p.computeBackoffMs(1)).isEqualTo(200L);
        assertThat(p.computeBackoffMs(2)).isEqualTo(400L);
        assertThat(p.computeBackoffMs(5)).isEqualTo(400L);
    }
}
