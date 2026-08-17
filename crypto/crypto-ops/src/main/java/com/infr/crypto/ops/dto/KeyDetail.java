package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 密钥详情响应（详设 §9.1 GET /api/v1/keys/{keyId}）。
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class KeyDetail {

    /** 密钥逻辑 ID */
    private String keyId;

    /** 密钥名称 */
    private String keyName;

    /** 用途 */
    private String purpose;

    /** 算法 */
    private String algorithm;

    /** 当前版本 */
    private int currentVersion;

    /** 状态：ACTIVE/INACTIVE/DESTROYED */
    private String status;

    /** 创建时间 */
    private Instant createdAt;

    /** 最近轮换时间 */
    private Instant lastRotatedAt;
}
