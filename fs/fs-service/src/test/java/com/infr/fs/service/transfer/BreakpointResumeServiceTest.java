package com.infr.fs.service.transfer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.infr.fs.common.statecenter.StateCenterClient.InMemoryStateCenter;
import com.infr.fs.service.entity.ChunkRecord;
import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.mapper.ChunkRecordMapper;
import com.infr.fs.service.mapper.FileItemMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 断点续传服务测试（FS 详设 §4.1）
 * <p>
 * 双数据源位点：DB Done ∪ StateCenter 位点
 */
class BreakpointResumeServiceTest {

    private ChunkRecordMapper chunkRecordMapper;
    private FileItemMapper fileItemMapper;
    private InMemoryStateCenter stateCenter;
    private BreakpointResumeService service;

    @BeforeEach
    void setUp() {
        chunkRecordMapper = mock(ChunkRecordMapper.class);
        fileItemMapper = mock(FileItemMapper.class);
        stateCenter = new InMemoryStateCenter();
        service = new BreakpointResumeService(chunkRecordMapper, fileItemMapper, stateCenter);
    }

    @Test
    void getDoneChunkNos_unionsDbAndStateCenter() {
        // 真实实现中 DB 查询会按 status=DONE 过滤；此处 mock 仅返回已完成的记录
        ChunkRecord c1 = new ChunkRecord();
        c1.setFileId("f1");
        c1.setChunkNo(1);
        c1.setStatus(ChunkStateMachine.DONE);
        when(chunkRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(c1));

        // StateCenter 已登记分片 3
        stateCenter.appendDoneChunk("f1", 3);

        var done = service.getDoneChunkNos("f1");
        assertTrue(done.contains(1));
        assertTrue(done.contains(3));
        assertTrue(!done.contains(2), "未完成的分片不应出现在 done 集合");
        assertEquals(2, done.size());
    }

    @Test
    void markChunkDone_writesToStateCenter() {
        service.markChunkDone("f1", 5);
        assertTrue(stateCenter.getDoneChunks("f1").contains(5));
    }

    @Test
    void calcTransferredBytes_partialChunks() {
        FileItem item = new FileItem();
        item.setFileId("f1");
        item.setSize(20L);
        item.setChunkSize(8);
        when(fileItemMapper.selectById("f1")).thenReturn(item);

        // 分片1全量(8) + 分片2全量(8) + 分片3部分(4=20-16)
        stateCenter.appendDoneChunk("f1", 1);
        stateCenter.appendDoneChunk("f1", 2);
        stateCenter.appendDoneChunk("f1", 3);

        long bytes = service.calcTransferredBytes("f1");
        assertEquals(20L, bytes);
    }

    @Test
    void calcTransferredBytes_itemMissing_returnsZero() {
        when(fileItemMapper.selectById("nope")).thenReturn(null);
        assertEquals(0L, service.calcTransferredBytes("nope"));
    }
}
