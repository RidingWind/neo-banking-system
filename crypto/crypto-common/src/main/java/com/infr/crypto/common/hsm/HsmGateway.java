package com.infr.crypto.common.hsm;

/**
 * HSM 适配层接口（详设 §2.4, D-2）
 * <p>
 * 封装 HSM 厂商接口差异，提供统一的密码运算能力。
 * 生产环境替换为厂商实现，开发环境使用 {@link SoftwareHsmGateway} 软件兜底。
 * <p>
 * 安全约束：
 * <ul>
 *   <li>密钥本体（明文/私钥）永不落数据库，仅存于 HSM</li>
 *   <li>私钥永不落盘/不出硬件/不网络传输（REQ-K1/K2）</li>
 *   <li>所有随机数由 HSM 内部 DRBG 生成（H-4）</li>
 * </ul>
 */
public interface HsmGateway {

    /**
     * 生成密钥（DRBG 生成，私钥永不出 HSM）
     *
     * @param algorithm 算法：SM2/SM4/AES-256/RSA
     * @param keyType   密钥类型：DEK/SignKey/AuditKey
     * @return 密钥句柄（HSM 内部标识，非密钥本体）
     */
    String generateKey(String algorithm, String keyType);

    /**
     * 用 KEK 包装 DEK（返回包装密文，DEK 明文不离开 HSM）
     *
     * @param dekHandle  DEK 在 HSM 内的句柄
     * @param kekHandle  KEK 在 HSM 内的句柄
     * @return KEK 包装后的 DEK 密文
     */
    byte[] wrapKey(String dekHandle, String kekHandle);

    /**
     * 用 KEK 解包 DEK 包装密文（解包后的 DEK 仍在 HSM 内，返回句柄）
     *
     * @param wrappedDek KEK 包装后的 DEK 密文
     * @param kekHandle  KEK 在 HSM 内的句柄
     * @return DEK 在 HSM 内的句柄
     */
    String unwrapKey(byte[] wrappedDek, String kekHandle);

    /**
     * 对称加密（GCM 模式）
     *
     * @param keyHandle     密钥句柄
     * @param plaintext     明文
     * @param ivNonce       IV/Nonce（96-bit，由 {@link NonceGenerator} 生成）
     * @param aad           附加认证数据
     * @return 密文 + authTag（ciphertext || authTag）
     */
    byte[] encryptSymmetric(String keyHandle, byte[] plaintext, byte[] ivNonce, byte[] aad);

    /**
     * 对称解密（GCM 模式）
     *
     * @param keyHandle      密钥句柄
     * @param ciphertextWithTag 密文 + authTag
     * @param ivNonce        IV/Nonce
     * @param aad            附加认证数据
     * @return 明文
     */
    byte[] decryptSymmetric(String keyHandle, byte[] ciphertextWithTag, byte[] ivNonce, byte[] aad);

    /**
     * SM2 签名 / RSA 签名
     *
     * @param keyHandle 签名密钥句柄
     * @param data      待签名数据（通常是 SM3 摘要）
     * @return 签名值
     */
    byte[] sign(String keyHandle, byte[] data);

    /**
     * SM2 验签 / RSA 验签
     *
     * @param keyHandle 验签密钥句柄（公钥）
     * @param data      原始数据
     * @param signature 签名值
     * @return 是否验签通过
     */
    boolean verify(String keyHandle, byte[] data, byte[] signature);

    /**
     * 销毁密钥（物理销毁，不可恢复）
     *
     * @param keyHandle 密钥句柄
     */
    void destroyKey(String keyHandle);

    /**
     * 检查 HSM 连接健康
     */
    boolean healthCheck();
}
