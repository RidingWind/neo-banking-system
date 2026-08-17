package com.infr.fs.service.gateway.chunk;

import com.infr.fs.api.dto.ChunkUploadRequest;
import com.infr.fs.api.dto.NextChunkResponse;
import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.service.audit.AuditService;
import com.infr.fs.service.entity.FileItem;
import com.infr.fs.service.mapper.FileItemMapper;
import com.infr.fs.service.transfer.BreakpointResumeService;
import com.infr.fs.service.transfer.ChunkPlanner;
import com.infr.fs.service.transfer.TransferEngine;
import org.springframework.stereotype.Service;

import java.util.Base64;
import java.util.Set;

/**
 * 分片上传编排服务（FS 详设 §二 接口 5-6）
 */
@Service
public class ChunkService {

    private final TransferEngine transferEngine;
    private final BreakpointResumeService breakpointResume;
    private final FileItemMapper fileItemMapper;
    private final AuditService auditService;

    public ChunkService(TransferEngine transferEngine,
                        BreakpointResumeService breakpointResume,
                        FileItemMapper fileItemMapper,
                        AuditService auditService) {
        this.transferEngine = transferEngine;
        this.breakpointResume = breakpointResume;
        this.fileItemMapper = fileItemMapper;
        this.auditService = auditService;
    }

    /**
     * 接收分片（接口 5）。
     * <p>
     * 校验分片号、大小、指纹，落盘后推进状态机。全部分片完成后返回 nextChunkNo=-1。
     */
    public NextChunkResponse uploadChunk(ChunkUploadRequest req) {
        FileItem item = fileItemMapper.selectById(req.getFileId());
        if (item == null) {
            throw new FsException(ErrorCode.TASK_NOT_FOUND, "文件项不存在: " + req.getFileId());
        }
        byte[] data;
        try {
            data = Base64.getDecoder().decode(req.getBytes());
        } catch (IllegalArgumentException e) {
            throw new FsException(ErrorCode.INVALID_CHUNK, "分片数据 Base64 解码失败");
        }
        boolean allDone = transferEngine.receiveChunk(req.getFileId(), req.getChunkNo(), data, req.getChunkFingerprint());

        auditService.record("CHUNK_UPLOAD", "system", null, item.getTaskId(),
                "{\"fileId\":\"" + req.getFileId() + "\",\"chunkNo\":" + req.getChunkNo() + "}");

        return nextChunk(req.getFileId(), allDone);
    }

    /**
     * 计算下一个待传分片（接口 6，断点续传位点）。
     */
    public NextChunkResponse nextChunk(String fileId) {
        FileItem item = fileItemMapper.selectById(fileId);
        if (item == null) {
            throw new FsException(ErrorCode.TASK_NOT_FOUND, "文件项不存在: " + fileId);
        }
        int total = ChunkPlanner.chunkCount(item.getSize(), item.getChunkSize());
        Set<Integer> done = breakpointResume.getDoneChunkNos(fileId);
        if (done.size() >= total) {
            return NextChunkResponse.builder()
                    .nextChunkNo(-1)
                    .totalChunks(total)
                    .completedChunks(total)
                    .build();
        }
        int next = 1;
        while (done.contains(next)) {
            next++;
        }
        return NextChunkResponse.builder()
                .nextChunkNo(next)
                .totalChunks(total)
                .completedChunks(done.size())
                .build();
    }

    private NextChunkResponse nextChunk(String fileId, boolean allDone) {
        if (allDone) {
            FileItem item = fileItemMapper.selectById(fileId);
            int total = ChunkPlanner.chunkCount(item.getSize(), item.getChunkSize());
            return NextChunkResponse.builder()
                    .nextChunkNo(-1)
                    .totalChunks(total)
                    .completedChunks(total)
                    .build();
        }
        return nextChunk(fileId);
    }
}
