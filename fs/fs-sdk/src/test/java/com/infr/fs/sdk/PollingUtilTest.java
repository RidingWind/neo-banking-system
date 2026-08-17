package com.infr.fs.sdk;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * PollingUtil 轮询工具测试（FS 详设 §3.1）。
 */
class PollingUtilTest {

    @Test
    void returnsWhenTerminalReached() throws Exception {
        int[] calls = {0};
        String status = PollingUtil.pollUntilTerminal(10L, 5000L,
                () -> {
                    calls[0]++;
                    return calls[0] >= 3 ? "SUCCESS" : "PROCESSING";
                },
                PollingUtil::isTerminal);
        assertThat(status).isEqualTo("SUCCESS");
        assertThat(calls[0]).isEqualTo(3);
    }

    @Test
    void timesOutWhenNeverTerminal() {
        assertThatThrownBy(() -> PollingUtil.pollUntilTerminal(5L, 50L,
                () -> "PROCESSING", PollingUtil::isTerminal))
                .isInstanceOf(TimeoutException.class);
    }
}
