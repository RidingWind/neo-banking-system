package com.infr.fs.api.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 审计链校验请求（FS 详设 §二 接口 7）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditVerifyRequest {

    @NotNull
    private Long seqFrom;

    @NotNull
    private Long seqTo;
}
