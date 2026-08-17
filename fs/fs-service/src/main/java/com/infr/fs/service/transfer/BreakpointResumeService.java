package com.infr.fs.service.transfer;

import com.infr.fs.common.statecenter.StateCenterClient;
import com.infr.fs.service.entity.ChunkRecord;
import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.mapper.ChunkRecordMapper;
import com.infr.fs.service.mapper.FileItemMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 断点续传服务（FS 详设 §4.1）
 * <p>
 * 双数据源位点：
 * <ul>
 *   <li>DB：fs_chunk_record 每分片状态（权威）</li>
 *   <li>StateCenter：chunk:done:{fileId} 已登记分片号（快速位点）</li>
 * </ul>
 * 续传时取「DB Done ∪ StateCenter 位点」作为已成功分片集合，客户端仅重传缺失分片。
 */
@Service
public class BreakpointResumeService {

    private final ChunkRecordMapper chunkRecordMapper;
    private final FileItemMapper fileItemMapper;
    private final StateCenterClient stateCenter;

    public BreakpointResumeService(ChunkRecordMapper chunkRecordMapper,
                                   FileItemMapper fileItemMapper,
                                   StateCenterClient stateCenter) {
        this.chunkRecordMapper = chunkRecordMapper;
        this.fileItemMapper = fileItemMapper;
        this.stateCenter = stateCenter;
    }

    /**
     * 计算已成功分片号集合（断点续传位点）。
     */
    public Set<Integer> getDoneChunkNos(String fileId) {
        List<ChunkRecord> done = chunkRecordMapper.selectList(
                new LambdaQueryWrapper<ChunkRecord>()
                        .eq(ChunkRecord::getFileId, fileId)
                        .eq(ChunkRecord::getStatus, ChunkStateMachine.DONE));
        Set<Integer> dbDone = done.stream()
                .map(ChunkRecord::getChunkNo)
                .collect(Collectors.toSet());
        Set<Integer> scDone = stateCenter.getDoneChunks(fileId);
        dbDone.addAll(scDone);
        return dbDone;
    }

    /**
     * 分片上传成功后登记位点。
     */
    public void markChunkDone(String fileId, int chunkNo) {
        stateCenter.appendDoneChunk(fileId, chunkNo);
    }

    /**
     * 计算文件项已上传字节数（用于进度展示）。
     */
    public long calcTransferredBytes(String fileId) {
        Set<Integer> done = getDoneChunkNos(fileId);
        FileItem item = fileItemMapper.selectById(fileId);
        if (item == null || item.getChunkSize() == null) {
            return 0;
        }
        long size = item.getSize() == null ? 0 : item.getSize();
        int chunkSize = item.getChunkSize();
        long sum = 0;
        for (Integer no : done) {
            long start = (long) (no - 1) * chunkSize;
            sum += Math.min(start + chunkSize, size) - start;
        }
        return sum;
    }
}
