package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 签发证书请求（详设 §9.1 POST /api/v1/certs）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssueCertRequest {

    /** 主体 CN */
    private String commonName;

    /** 证书用途：SIGN/ENCRYPT */
    private String purpose;

    /** 签发算法，如 SM2 */
    private String algorithm;

    /** 有效期天数 */
    private int validityDays;

    /** 关联密钥 ID（可选，若已有密钥对则复用） */
    private String keyId;
}
