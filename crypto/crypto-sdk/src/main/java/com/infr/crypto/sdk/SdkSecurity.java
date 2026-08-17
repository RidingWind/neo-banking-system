package com.infr.crypto.sdk;

import com.infr.crypto.common.envelope.CiphertextEnvelope;
import com.infr.crypto.common.envelope.EnvelopeCodec;

/**
 * SDK 安全基线（详设 L-3/L-4）
 * <p>
 * SDK 安全约束：
 * <ul>
 *   <li>不落盘：密钥/密文不在客户端磁盘持久化</li>
 *   <li>不日志关联：不记录可关联密钥与明文的日志</li>
 *   <li>校验信封：解密前校验信封格式与 magic</li>
 *   <li>版本兼容：信封格式向前兼容（D-5）</li>
 *   <li>禁止自生成 CSPRNG：随机数由 HSM 提供（H-4/AC-14）</li>
 * </ul>
 */
public final class SdkSecurity {

    private SdkSecurity() {
    }

    /**
     * 校验信封格式（SDK 解密前必须校验）
     *
     * @param envelopeBase64 Base64 编码的信封
     * @return 解析后的信封
     * @throws com.infr.crypto.common.error.CryptoException 如果信封格式无效或被篡改
     */
    public static CiphertextEnvelope validateEnvelope(String envelopeBase64) {
        CiphertextEnvelope envelope = EnvelopeCodec.decodeFromBase64(envelopeBase64);
        // 校验 magic
        if (envelope.getMagic() == null || envelope.getMagic().length < 4) {
            throw new com.infr.crypto.common.error.CryptoException(
                    com.infr.crypto.common.error.ErrorCode.ENVELOPE_INVALID, "invalid magic length");
        }
        // 校验必需字段
        if (envelope.getKeyId() == null || envelope.getKeyId().isBlank()) {
            throw new com.infr.crypto.common.error.CryptoException(
                    com.infr.crypto.common.error.ErrorCode.ENVELOPE_INVALID, "missing keyId");
        }
        if (envelope.getAlgorithm() == null || envelope.getAlgorithm().isBlank()) {
            throw new com.infr.crypto.common.error.CryptoException(
                    com.infr.crypto.common.error.ErrorCode.ENVELOPE_INVALID, "missing algorithm");
        }
        if (envelope.getIvNonce() == null || envelope.getIvNonce().length != 12) {
            throw new com.infr.crypto.common.error.CryptoException(
                    com.infr.crypto.common.error.ErrorCode.ENVELOPE_INVALID, "invalid ivNonce length");
        }
        return envelope;
    }

    /**
     * 安全校验日志消息（脱敏，不关联密钥与明文）
     */
    public static String safeLog(String op, String keyId, int keyVersion) {
        // 只记录操作类型和 keyId/version，不记录明文或密文
        return "op=" + op + ", keyId=" + keyId + ", v=" + keyVersion;
    }
}
