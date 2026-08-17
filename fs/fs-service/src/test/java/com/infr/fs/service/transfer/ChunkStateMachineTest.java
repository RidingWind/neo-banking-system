package com.infr.fs.service.transfer;

import com.infr.fs.common.error.FsException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 分片状态机测试（FS 详设 §4.1）
 */
class ChunkStateMachineTest {

    @Test
    void legalTransitions() {
        assertEquals(ChunkStateMachine.UPLOADING, ChunkStateMachine.transition(ChunkStateMachine.PENDING, ChunkStateMachine.UPLOADING));
        assertEquals(ChunkStateMachine.DONE, ChunkStateMachine.transition(ChunkStateMachine.UPLOADING, ChunkStateMachine.DONE));
        assertEquals(ChunkStateMachine.FAILED, ChunkStateMachine.transition(ChunkStateMachine.UPLOADING, ChunkStateMachine.FAILED));
        assertEquals(ChunkStateMachine.UPLOADING, ChunkStateMachine.transition(ChunkStateMachine.FAILED, ChunkStateMachine.UPLOADING));
        assertEquals(ChunkStateMachine.DONE, ChunkStateMachine.transition(ChunkStateMachine.FAILED, ChunkStateMachine.DONE));
    }

    @Test
    void done_isTerminal() {
        assertThrows(FsException.class,
                () -> ChunkStateMachine.transition(ChunkStateMachine.DONE, ChunkStateMachine.UPLOADING));
        assertThrows(FsException.class,
                () -> ChunkStateMachine.transition(ChunkStateMachine.DONE, ChunkStateMachine.FAILED));
    }

    @Test
    void pending_cannotJumpToDoneOrFailed() {
        assertThrows(FsException.class,
                () -> ChunkStateMachine.transition(ChunkStateMachine.PENDING, ChunkStateMachine.DONE));
        assertThrows(FsException.class,
                () -> ChunkStateMachine.transition(ChunkStateMachine.PENDING, ChunkStateMachine.FAILED));
    }

    @Test
    void failed_cannotGoBackToPending() {
        assertThrows(FsException.class,
                () -> ChunkStateMachine.transition(ChunkStateMachine.FAILED, ChunkStateMachine.PENDING));
    }
}
