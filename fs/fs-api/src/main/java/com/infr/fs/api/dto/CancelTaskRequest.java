package com.infr.fs.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 任务取消请求（FS 详设 §二 接口 3）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelTaskRequest {
    private String reason;
}
