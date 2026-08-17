package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 发起封存请求（详设 §9.1 POST /api/v1/seal）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SealRequest {

    /** 封存目标资源 ID */
    private String resourceId;

    /** 封存类型：KEY_DESTROY / KEY_MIGRATE / CERT_REVOKE */
    private String sealType;

    /** 申请人 ID */
    private String applicantId;

    /** 理由 */
    private String reason;
}
