package com.infr.fs.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 创建任务响应（FS 详设 §二 接口 1）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponse {

    private String taskId;
    private String recordId;
    private String status;       // Pending/Transferring/Verifying/Success/Failed/Cancelled/Retrying

    /** 文件项列表 */
    private List<FileItemInfo> files;

    /**
     * 文件项信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FileItemInfo {
        private String fileId;
        private String fileName;
        private Long size;
        private Integer chunkCount;
        private Integer chunkSize;
        private String status;
        private Integer uploadedChunks;
    }
}
