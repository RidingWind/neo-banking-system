package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建密钥请求（详设 §9.1 POST /api/v1/keys）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateKeyRequest {

    /** 密钥逻辑名称 */
    private String keyName;

    /** 密钥用途：ENCRYPT/DECRYPT/SIGN/VERIFY/MAC */
    private String purpose;

    /** 算法，如 SM4, SM2, AES-256 */
    private String algorithm;

    /** 密钥版本数，默认 1 */
    @Builder.Default
    private int version = 1;
}
