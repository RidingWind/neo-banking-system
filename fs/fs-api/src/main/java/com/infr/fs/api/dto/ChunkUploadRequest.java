package com.infr.fs.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分片上传请求（FS 详设 §二 接口 5）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChunkUploadRequest {

    @NotBlank
    private String taskId;

    @NotBlank
    private String fileId;

    @NotNull
    private Integer chunkNo;

    /** 分片指纹（SHA-256/SM3，用于校验完整性） */
    private String chunkFingerprint;

    /** 分片数据（Base64） */
    @NotBlank
    private String bytes;

    /** 总分片数 */
    private Integer totalChunks;
}
