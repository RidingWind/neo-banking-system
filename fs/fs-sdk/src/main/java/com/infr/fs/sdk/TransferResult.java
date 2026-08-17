package com.infr.fs.sdk;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 传输结果（FS 详设 §3.1）
 * <p>
 * 上传完成或幂等命中终态解包时返回，透明暴露 SUCCESS / FAILED 结果。
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class TransferResult {

    /** 任务 ID */
    private String taskId;

    /** 记录 ID */
    private String recordId;

    /** 终态状态：SUCCESS / FAILED */
    private String status;

    /** 终态结果（SUCCESS / FAILED） */
    private String result;

    /** 已传输字节 */
    private long transferredBytes;

    /** 总字节 */
    private long totalBytes;

    /** 传输耗时（毫秒） */
    private long durationMs;

    /** 错误信息（失败时填充） */
    private String errorMessage;

    /** 是否成功 */
    public boolean isSuccess() {
        return "SUCCESS".equalsIgnoreCase(status) || "SUCCESS".equalsIgnoreCase(result);
    }
}
