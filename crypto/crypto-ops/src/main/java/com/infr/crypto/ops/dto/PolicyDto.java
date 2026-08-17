package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 策略配置（详设 §9.1 PUT /api/v1/policies/{key}）。
 * <p>
 * 策略更新需双人审批（四权分立 §4）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyDto {

    /** 策略键名，如 crypto.algo.whitelist */
    private String key;

    /** 策略值（JSON 字符串或纯文本） */
    private String value;

    /** 备注 */
    private String remark;

    /** 审批人 ID（双人审批要求） */
    private String approverId;
}
