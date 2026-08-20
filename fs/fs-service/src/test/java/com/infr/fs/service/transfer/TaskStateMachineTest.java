package com.infr.fs.service.transfer;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 任务状态机测试（FS 详设 §4.1）。
 * 对应测试案例：FS-TC-009/010/011/012/013/014/015/016。
 */
class TaskStateMachineTest {

    @Test
    void happyPath_pendingToSuccess() {
        assertThat(TaskStateMachine.transition(TaskStateMachine.PENDING, TaskStateMachine.TRANSFERRING))
                .isEqualTo(TaskStateMachine.TRANSFERRING);
        assertThat(TaskStateMachine.transition(TaskStateMachine.TRANSFERRING, TaskStateMachine.VERIFYING))
                .isEqualTo(TaskStateMachine.VERIFYING);
        assertThat(TaskStateMachine.transition(TaskStateMachine.VERIFYING, TaskStateMachine.SUCCESS))
                .isEqualTo(TaskStateMachine.SUCCESS);
    }

    @Test
    void transition_fromFinalState_throws() {
        assertThatThrownBy(() -> TaskStateMachine.transition(TaskStateMachine.SUCCESS, TaskStateMachine.TRANSFERRING))
                .isInstanceOf(FsException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_ARGUMENT);
        assertThatThrownBy(() -> TaskStateMachine.transition(TaskStateMachine.CANCELLED, TaskStateMachine.PENDING))
                .isInstanceOf(FsException.class);
    }

    @Test
    void transition_skipState_throws() {
        // Pending 不能直接到 Success
        assertThatThrownBy(() -> TaskStateMachine.transition(TaskStateMachine.PENDING, TaskStateMachine.SUCCESS))
                .isInstanceOf(FsException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_ARGUMENT);
    }

    @Test
    void cancel_fromPendingOrTransferring_allowed() {
        assertThat(TaskStateMachine.transition(TaskStateMachine.PENDING, TaskStateMachine.CANCELLED))
                .isEqualTo(TaskStateMachine.CANCELLED);
        assertThat(TaskStateMachine.transition(TaskStateMachine.TRANSFERRING, TaskStateMachine.CANCELLED))
                .isEqualTo(TaskStateMachine.CANCELLED);
    }

    @Test
    void cancel_fromVerifying_throws() {
        assertThatThrownBy(() -> TaskStateMachine.transition(TaskStateMachine.VERIFYING, TaskStateMachine.CANCELLED))
                .isInstanceOf(FsException.class);
    }

    @Test
    void retry_failedToRetryingToTransferring() {
        assertThat(TaskStateMachine.transition(TaskStateMachine.FAILED, TaskStateMachine.RETRYING))
                .isEqualTo(TaskStateMachine.RETRYING);
        assertThat(TaskStateMachine.transition(TaskStateMachine.RETRYING, TaskStateMachine.TRANSFERRING))
                .isEqualTo(TaskStateMachine.TRANSFERRING);
    }

    @Test
    void retry_fromSuccess_throws() {
        assertThatThrownBy(() -> TaskStateMachine.transition(TaskStateMachine.SUCCESS, TaskStateMachine.RETRYING))
                .isInstanceOf(FsException.class);
    }

    @Test
    void isFinal_recognizesAllFinalStates() {
        assertThat(TaskStateMachine.isFinal(TaskStateMachine.SUCCESS)).isTrue();
        assertThat(TaskStateMachine.isFinal(TaskStateMachine.FAILED)).isTrue();
        assertThat(TaskStateMachine.isFinal(TaskStateMachine.CANCELLED)).isTrue();
        assertThat(TaskStateMachine.isFinal(TaskStateMachine.PENDING)).isFalse();
        assertThat(TaskStateMachine.isFinal(TaskStateMachine.TRANSFERRING)).isFalse();
    }

    @Test
    void settle_terminalState_returnsItself() {
        assertThat(TaskStateMachine.settle(TaskStateMachine.SUCCESS, TaskStateMachine.TRANSFERRING))
                .isEqualTo(TaskStateMachine.SUCCESS);
        assertThat(TaskStateMachine.settle(TaskStateMachine.FAILED, TaskStateMachine.RETRYING))
                .isEqualTo(TaskStateMachine.FAILED);
    }

    @Test
    void settle_nonTerminal_appliesTransition() {
        assertThat(TaskStateMachine.settle(TaskStateMachine.PENDING, TaskStateMachine.TRANSFERRING))
                .isEqualTo(TaskStateMachine.TRANSFERRING);
    }

    @Test
    void transition_unknownState_throwsInternalError() {
        assertThatThrownBy(() -> TaskStateMachine.transition("Unknown", TaskStateMachine.PENDING))
                .isInstanceOf(FsException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INTERNAL_ERROR);
    }
}
