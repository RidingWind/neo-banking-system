package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 证书详情响应（详设 §9.1 GET /api/v1/certs/{certId}）。
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class CertDetail {

    /** 证书 ID */
    private String certId;

    /** 主体 CN */
    private String commonName;

    /** 用途 */
    private String purpose;

    /** 算法 */
    private String algorithm;

    /** 签发者 */
    private String issuer;

    /** 序列号 */
    private String serialNumber;

    /** 状态：VALID/EXPIRED/REVOKED */
    private String status;

    /** 生效时间 */
    private Instant notBefore;

    /** 过期时间 */
    private Instant notAfter;

    /** 关联密钥 ID */
    private String keyId;
}
