package com.infr.fs.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 任务重试请求（FS 详设 §二 接口 4）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetryTaskRequest {

    /** 可选覆盖原重试策略 */
    private TransferOptions.RetryPolicy retryPolicy;
}
