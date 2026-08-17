package com.infr.fs.service.recon;

import com.infr.fs.common.error.FsException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 对账状态机与回执解析单元测试（FS 详设 §4.5）
 */
class ReconStateMachineTest {

    @Test
    void sentToMatched() {
        assertThat(ReconStateMachine.transition("Sent", "Matched"))
                .isEqualTo("Matched");
    }

    @Test
    void sentToTimeoutToResentToSent() {
        assertThat(ReconStateMachine.transition("Sent", "Timeout"))
                .isEqualTo("Timeout");
        assertThat(ReconStateMachine.transition("Timeout", "Resent"))
                .isEqualTo("Resent");
        assertThat(ReconStateMachine.transition("Resent", "Sent"))
                .isEqualTo("Sent");
    }

    @Test
    void matchedIsFinal() {
        assertThat(ReconStateMachine.isFinal("Matched")).isTrue();
        assertThatThrownBy(() -> ReconStateMachine.transition("Matched", "Resent"))
                .isInstanceOf(FsException.class);
    }

    @Test
    void parseSwiftFin() {
        var fields = ReceiptParser.parse("SWIFT-FIN", "{20:MSG001\n79:Matched}");
        assertThat(fields.get("msgId")).isEqualTo("MSG001");
        assertThat(fields.get("channel")).isEqualTo("SWIFT-FIN");
    }
}
