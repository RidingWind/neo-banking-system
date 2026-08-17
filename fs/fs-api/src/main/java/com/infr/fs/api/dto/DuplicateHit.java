package com.infr.fs.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 幂等命中时的重复信息（FS 详设 §4.2, A-1）
 * <p>
 * 409 DUPLICATE 响应返回：existingRecordId / status / result。
 * SDK 按终态解包（SUCCESS/FAILED 透明返回），PROCESSING 轮询至终态。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateHit {

    /** 已存在的记录 ID */
    private String existingRecordId;

    /** 已有任务的状态 */
    private String status;       // Pending/Transferring/Verifying/Success/Failed/PROCESSING

    /** 已有任务的结果（终态时填充） */
    private String result;

    /** 已有任务 ID */
    private String existingTaskId;

    /** 是否终态 */
    public boolean isTerminal() {
        return "SUCCESS".equalsIgnoreCase(status)
                || "FAILED".equalsIgnoreCase(status)
                || "Success".equals(status)
                || "Failed".equals(status);
    }
}
