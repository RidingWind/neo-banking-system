package com.infr.fs.api.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 外部适配器回执通知（FS 详设 §二 接口 9，内部）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconNotifyRequest {

    @NotBlank
    private String batchNo;

    @NotBlank
    private String receiptHash;

    @NotBlank
    private String status;       // Matched/Mismatch

    private String matchKey;
}
