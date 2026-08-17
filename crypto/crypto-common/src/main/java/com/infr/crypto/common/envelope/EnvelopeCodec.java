package com.infr.crypto.common.envelope;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 密文信封编解码器（详设 §8.6）
 * <p>
 * 编码规范：
 * <ul>
 *   <li>定长字段固定大端字节序</li>
 *   <li>变长字段"4 字节长度前缀（大端）+ 值"</li>
 *   <li>统一 Base64 编码</li>
 *   <li>magic 固定魔数标识版本</li>
 * </ul>
 * SDK 主版本间信封格式向前兼容，支持滚动升级（D-5）。
 */
public final class EnvelopeCodec {

    private static final Base64.Encoder B64_ENCODER = Base64.getEncoder();
    private static final Base64.Decoder B64_DECODER = Base64.getDecoder();

    private EnvelopeCodec() {
    }

    /**
     * 将信封序列化为二进制（定长+变长，大端）
     */
    public static byte[] encode(CiphertextEnvelope envelope) {
        if (envelope == null) {
            throw new CryptoException(ErrorCode.ENVELOPE_INVALID, "envelope is null");
        }
        byte[] magic = envelope.getMagic() != null ? envelope.getMagic() : CiphertextEnvelope.MAGIC_V1;

        byte[] keyIdBytes = envelope.getKeyId().getBytes(StandardCharsets.UTF_8);
        byte[] algoBytes = envelope.getAlgorithm().getBytes(StandardCharsets.UTF_8);
        byte[] modeBytes = envelope.getMode().getBytes(StandardCharsets.UTF_8);
        byte[] ivNonce = envelope.getIvNonce();
        byte[] ciphertext = envelope.getCiphertext();
        byte[] authTag = envelope.getAuthTag() != null ? envelope.getAuthTag() : new byte[0];

        // 计算总长度
        int totalLen = 4 /*magic*/
                + 4 + keyIdBytes.length
                + 4 /*keyVersion*/
                + 4 + algoBytes.length
                + 4 + modeBytes.length
                + 4 + ivNonce.length
                + 4 + ciphertext.length
                + 4 + authTag.length
                + 4 /*formatVersion*/;

        ByteBuffer buf = ByteBuffer.allocate(totalLen);
        // magic（定长 4 字节）
        buf.put(magic);
        // keyId（变长）
        buf.putInt(keyIdBytes.length).put(keyIdBytes);
        // keyVersion（定长）
        buf.putInt(envelope.getKeyVersion());
        // algorithm（变长）
        buf.putInt(algoBytes.length).put(algoBytes);
        // mode（变长）
        buf.putInt(modeBytes.length).put(modeBytes);
        // ivNonce（变长）
        buf.putInt(ivNonce.length).put(ivNonce);
        // ciphertext（变长）
        buf.putInt(ciphertext.length).put(ciphertext);
        // authTag（变长）
        buf.putInt(authTag.length).put(authTag);
        // envelopeFormatVersion（定长）
        buf.putInt(envelope.getEnvelopeFormatVersion());

        return buf.array();
    }

    /**
     * 将信封序列化为 Base64 字符串
     */
    public static String encodeToBase64(CiphertextEnvelope envelope) {
        return B64_ENCODER.encodeToString(encode(envelope));
    }

    /**
     * 从二进制反序列化信封
     */
    public static CiphertextEnvelope decode(byte[] bytes) {
        if (bytes == null || bytes.length < 4) {
            throw new CryptoException(ErrorCode.ENVELOPE_INVALID, "bytes too short");
        }
        ByteBuffer buf = ByteBuffer.wrap(bytes);

        // magic（定长 4 字节）
        byte[] magic = new byte[4];
        buf.get(magic);
        // 校验魔数（向前兼容：未来版本可在此扩展）
        if (!isValidMagic(magic)) {
            throw new CryptoException(ErrorCode.ENVELOPE_INVALID, "invalid magic: " + bytesToHex(magic));
        }

        // keyId（变长）
        byte[] keyIdBytes = readLengthPrefixed(buf);
        // keyVersion（定长）
        int keyVersion = buf.getInt();
        // algorithm（变长）
        byte[] algoBytes = readLengthPrefixed(buf);
        // mode（变长）
        byte[] modeBytes = readLengthPrefixed(buf);
        // ivNonce（变长）
        byte[] ivNonce = readLengthPrefixed(buf);
        // ciphertext（变长）
        byte[] ciphertext = readLengthPrefixed(buf);
        // authTag（变长）
        byte[] authTag = readLengthPrefixed(buf);
        // envelopeFormatVersion（定长）
        int formatVersion = buf.getInt();

        return CiphertextEnvelope.builder()
                .magic(magic)
                .keyId(new String(keyIdBytes, StandardCharsets.UTF_8))
                .keyVersion(keyVersion)
                .algorithm(new String(algoBytes, StandardCharsets.UTF_8))
                .mode(new String(modeBytes, StandardCharsets.UTF_8))
                .ivNonce(ivNonce)
                .ciphertext(ciphertext)
                .authTag(authTag.length > 0 ? authTag : null)
                .envelopeFormatVersion(formatVersion)
                .build();
    }

    /**
     * 从 Base64 字符串反序列化信封
     */
    public static CiphertextEnvelope decodeFromBase64(String base64) {
        return decode(B64_DECODER.decode(base64));
    }

    private static byte[] readLengthPrefixed(ByteBuffer buf) {
        int len = buf.getInt();
        if (len < 0 || len > buf.remaining()) {
            throw new CryptoException(ErrorCode.ENVELOPE_INVALID,
                    "invalid length prefix: " + len + ", remaining: " + buf.remaining());
        }
        byte[] data = new byte[len];
        buf.get(data);
        return data;
    }

    private static boolean isValidMagic(byte[] magic) {
        // 校验 magic 前缀是否为 "CRP"
        return magic.length >= 4
                && magic[0] == 0x43 && magic[1] == 0x52 && magic[2] == 0x50;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }
}
