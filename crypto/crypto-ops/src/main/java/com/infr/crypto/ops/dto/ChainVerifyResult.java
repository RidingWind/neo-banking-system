package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 哈希链校验结果（详设 §9.1 POST /api/v1/audit/verify-chain）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChainVerifyResult {

    /** 是否通过 */
    private boolean valid;

    /** 校验条目数 */
    private long checkedCount;

    /** 首个断裂点序号（无断裂则为 -1） */
    private long breakAtSeq;

    /** 说明 */
    private String message;
}
