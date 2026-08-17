package com.infr.fs.service.gateway.controller;

import com.infr.fs.api.dto.ApiResp;
import com.infr.fs.api.dto.ChunkUploadRequest;
import com.infr.fs.api.dto.NextChunkResponse;
import com.infr.fs.service.gateway.chunk.ChunkService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 分片上传控制器（FS 详设 §二 接口 5-6）
 * <p>
 * POST /api/v1/transfers/chunks      分片上传
 * GET  /api/v1/transfers/next-chunk  获取下一个待传分片（断点续传）
 */
@RestController
@RequestMapping("/api/v1/transfers")
public class FileChunkController {

    private final ChunkService chunkService;

    public FileChunkController(ChunkService chunkService) {
        this.chunkService = chunkService;
    }

    /**
     * 分片上传（接口 5）。
     */
    @PostMapping("/chunks")
    public ApiResp<NextChunkResponse> uploadChunk(@Valid @RequestBody ChunkUploadRequest req) {
        NextChunkResponse resp = chunkService.uploadChunk(req);
        return ApiResp.ok(resp);
    }

    /**
     * 获取下一个待传分片（接口 6，断点续传位点）。
     */
    @GetMapping("/next-chunk")
    public ApiResp<NextChunkResponse> nextChunk(@RequestParam String fileId) {
        NextChunkResponse resp = chunkService.nextChunk(fileId);
        return ApiResp.ok(resp);
    }
}
