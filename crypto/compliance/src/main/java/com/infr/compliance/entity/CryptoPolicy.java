package com.infr.compliance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 策略配置实体（详设 §8.5 crypto_policy）
 * <p>
 * 策略配置项由 Nacos 下发 + 落库 crypto_policy 表。变更走双人审批，
 * 记录操作人与审批人，保证策略变更可审计、可追溯。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("crypto_policy")
public class CryptoPolicy {

    /** 策略键（主键），如 algo.whitelist / rotate.period */
    @TableId(type = IdType.INPUT)
    private String policyKey;

    /** 策略值，如 "SM2,SM3,SM4,AES-256,SHA-256" */
    private String policyValue;

    /** 生效范围，默认 global */
    private String scope;

    /** 操作人（发起变更的管理员A） */
    private String updatedBy;

    /** 最近更新时间 */
    private LocalDateTime updatedAt;

    /** 双人审批人（复核的管理员B） */
    private String approvalBy;
}
