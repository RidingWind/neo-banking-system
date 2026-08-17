package com.infr.fs.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 对账响应（FS 详设 §二 接口 8）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconResponse {

    private String batchNo;
    private String channelId;
    private String status;       // Sent/Matched/Mismatch/Timeout/Resent
    private String receiptHash;
    private String matchKey;
    private Long createTime;
    private Long matchedTime;
}
