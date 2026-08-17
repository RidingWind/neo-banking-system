package com.infr.fs.service.transfer;

import com.infr.fs.common.error.FsException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 分片规划器与分片状态机单元测试（FS 详设 §4.1）
 */
class ChunkPlannerTest {

    @Test
    void planDividesByChunkSize() {
        // 10MB 文件，4MB 分片 → 3 片（4+4+2）
        List<ChunkPlanner.ChunkPlan> plans = ChunkPlanner.plan(10L * 1024 * 1024, 4 * 1024 * 1024);
        assertThat(plans).hasSize(3);
        assertThat(plans.get(0).chunkNo).isEqualTo(1);
        assertThat(plans.get(0).size).isEqualTo(4L * 1024 * 1024);
        assertThat(plans.get(2).size).isEqualTo(2L * 1024 * 1024);
    }

    @Test
    void chunkCountExact() {
        assertThat(ChunkPlanner.chunkCount(0, 1024)).isEqualTo(1);
        assertThat(ChunkPlanner.chunkCount(1024, 1024)).isEqualTo(1);
        assertThat(ChunkPlanner.chunkCount(1025, 1024)).isEqualTo(2);
    }

    @Test
    void emptyFileSingleChunk() {
        List<ChunkPlanner.ChunkPlan> plans = ChunkPlanner.plan(0, 1024);
        assertThat(plans).hasSize(1);
        assertThat(plans.get(0).size).isZero();
    }

    @Test
    void chunkStateTransition() {
        assertThat(ChunkStateMachine.transition("Pending", "Uploading"))
                .isEqualTo("Uploading");
        assertThat(ChunkStateMachine.transition("Uploading", "Done"))
                .isEqualTo("Done");
        // Done 是终态
        assertThatThrownBy(() -> ChunkStateMachine.transition("Done", "Uploading"))
                .isInstanceOf(FsException.class);
    }
}
