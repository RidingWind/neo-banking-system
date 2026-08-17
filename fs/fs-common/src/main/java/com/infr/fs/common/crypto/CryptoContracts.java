package com.infr.fs.common.crypto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * FS→CRYPTO 调用契约 DTO（FS 详设 §3.2）
 * <p>
 * 四套密钥 + 审计签名能力：
 * <ul>
 *   <li>传输/静态加密：POST /kms/v1/transit/encrypt</li>
 *   <li>解密：POST /kms/v1/transit/decrypt</li>
 *   <li>文件签名：POST /kms/v1/sm2/sign（key_id=sign）</li>
 *   <li>审计签名：POST /kms/v1/sm2/sign（key_id=audit_sign）</li>
 * </ul>
 */
public final class CryptoContracts {

    private CryptoContracts() {
    }

    // === 传输加密 ===
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EncryptRequest {
        private String plaintext;      // Base64
        private String keyId;
        private Integer keyVersion;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EncryptResponse {
        private String ciphertext;     // Base64 密文信封
        private String dekRef;         // DEK 引用
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DecryptRequest {
        private String ciphertext;
        private String dekRef;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DecryptResponse {
        private String plaintext;      // Base64
    }

    // === SM2 签名（文件签名 + 审计签名共用端点，key_id 区分） ===
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Sm2SignRequest {
        private String messageHash;    // Base64(SM3 摘要)
        private String keyId;          // sign=文件签名 / audit_sign=审计签名
        private Integer keyVersion;
        private String signAlgorithm;  // SM2withSM3
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Sm2SignResponse {
        private String signature;      // Base64
        private String signerCertId;
        private Integer keyVersion;
        private String auditRef;       // 审计引用（审计签名时填充）
    }

    /**
     * 审计签名的密钥用途标识（FS 详设 §3.2）
     */
    public static final String KEY_PURPOSE_AUDIT_SIGN = "audit_sign";
    public static final String KEY_PURPOSE_FILE_SIGN = "sign";

    /**
     * CRYPTO 端点路径（FS 详设 §3.2）
     */
    public static final String ENDPOINT_TRANSIT_ENCRYPT = "/kms/v1/transit/encrypt";
    public static final String ENDPOINT_TRANSIT_DECRYPT = "/kms/v1/transit/decrypt";
    public static final String ENDPOINT_SM2_SIGN = "/kms/v1/sm2/sign";
}
