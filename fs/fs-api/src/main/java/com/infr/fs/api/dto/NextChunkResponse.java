package com.infr.fs.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 下一个待传分片响应（FS 详设 §二 接口 6）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NextChunkResponse {

    /** 下一个待传分片号（-1 表示全部传完） */
    private Integer nextChunkNo;

    /** 总分片数 */
    private Integer totalChunks;

    /** 已完成分片数 */
    private Integer completedChunks;
}
