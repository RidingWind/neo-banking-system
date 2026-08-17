package com.infr.fs.service.transfer;

import com.infr.fs.common.error.FsException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 任务状态机单元测试（FS 详设 §4.1）
 */
class TaskStateMachineTest {

    @Test
    void pendingCanTransferAndCancel() {
        assertThat(TaskStateMachine.transition("Pending", "Transferring"))
                .isEqualTo("Transferring");
        assertThat(TaskStateMachine.transition("Pending", "Cancelled"))
                .isEqualTo("Cancelled");
    }

    @Test
    void transferToVerifyToSuccess() {
        assertThat(TaskStateMachine.transition("Transferring", "Verifying"))
                .isEqualTo("Verifying");
        assertThat(TaskStateMachine.transition("Verifying", "Success"))
                .isEqualTo("Success");
    }

    @Test
    void illegalTransitionThrows() {
        assertThatThrownBy(() -> TaskStateMachine.transition("Pending", "Success"))
                .isInstanceOf(FsException.class);
        assertThatThrownBy(() -> TaskStateMachine.transition("Success", "Transferring"))
                .isInstanceOf(FsException.class);
    }

    @Test
    void finalStateSettleReturnsCurrent() {
        // 幂等解包：终态返回既有状态，不重复迁移
        assertThat(TaskStateMachine.settle("Success", "Transferring"))
                .isEqualTo("Success");
    }

    @Test
    void failedCanRetry() {
        assertThat(TaskStateMachine.transition("Failed", "Retrying"))
                .isEqualTo("Retrying");
        assertThat(TaskStateMachine.transition("Retrying", "Transferring"))
                .isEqualTo("Transferring");
    }
}
