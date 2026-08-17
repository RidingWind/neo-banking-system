package com.infr.crypto.sdk;

import com.infr.crypto.common.envelope.CiphertextEnvelope;
import com.infr.crypto.common.envelope.EnvelopeCodec;
import com.infr.crypto.common.error.CryptoException;

/**
 * 信封解析帮助类（SDK 侧）
 * <p>
 * 提供 SDK 用户便捷的信封序列化/反序列化/字段提取方法。
 */
public final class EnvelopeHelper {

    private EnvelopeHelper() {
    }

    /**
     * 从 Base64 字符串解析信封
     */
    public static CiphertextEnvelope parse(String base64) {
        return SdkSecurity.validateEnvelope(base64);
    }

    /**
     * 将信封序列化为 Base64 字符串
     */
    public static String serialize(CiphertextEnvelope envelope) {
        return EnvelopeCodec.encodeToBase64(envelope);
    }

    /**
     * 提取信封中的 keyId
     */
    public static String extractKeyId(String envelopeBase64) {
        return parse(envelopeBase64).getKeyId();
    }

    /**
     * 提取信封中的 keyVersion
     */
    public static int extractKeyVersion(String envelopeBase64) {
        return parse(envelopeBase64).getKeyVersion();
    }

    /**
     * 提取信封中的算法
     */
    public static String extractAlgorithm(String envelopeBase64) {
        return parse(envelopeBase64).getAlgorithm();
    }
}
