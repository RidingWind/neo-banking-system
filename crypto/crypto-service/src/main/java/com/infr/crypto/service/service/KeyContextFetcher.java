package com.infr.crypto.service.service;

/**
 * 密钥上下文获取接口（供 crypto-service 调用 key-service）
 * <p>
 * crypto-service 不直接读写密钥元数据表，一律经 key-service 获取密钥上下文（详设 §2.1）。
 */
public interface KeyContextFetcher {

    /**
     * 获取当前 Active 密钥上下文
     */
    KeyContext getActiveKeyContext(String keyId);

    /**
     * 获取指定版本的密钥上下文（解密时用）
     */
    KeyContext getKeyContext(String keyId, int keyVersion);

    /**
     * 密钥上下文（详设 §3.2 KeyContext）
     */
    record KeyContext(
            String keyId,
            int activeVersion,
            String keyStatus,     // Active/Rotating/Archived
            byte[] wrappedDek,    // KEK 包装密文
            String kekId,         // 当前保护 KEK 标识
            String algorithm,
            String purpose,
            String dekHandle      // HSM 内的 DEK 句柄（解包后）
    ) {
    }
}
