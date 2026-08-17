package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 封存流程状态（详设 §9.1 GET /api/v1/seal/{flowId}）。
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class SealFlowDto {

    /** 流程 ID */
    private String flowId;

    /** 封存类型 */
    private String sealType;

    /** 目标资源 ID */
    private String resourceId;

    /** 申请人 */
    private String applicantId;

    /** 审批人 */
    private String approverId;

    /** 状态：PENDING/APPROVED/REJECTED/EXECUTED */
    private String status;

    /** 申请时间 */
    private Instant createdAt;

    /** 审批时间 */
    private Instant approvedAt;
}
