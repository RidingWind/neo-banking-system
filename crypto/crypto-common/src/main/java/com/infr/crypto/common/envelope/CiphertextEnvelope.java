package com.infr.crypto.common.envelope;

import lombok.Builder;
import lombok.Data;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * 密文信封（详设 §2.2 / §8.6）
 * <p>
 * 定长字段固定大端字节序；变长字段"长度前缀 + 值"；统一 Base64；magic 固定魔数标识版本。
 * 信封元数据（Version/IV/Nonce/算法标识）纳入 GCM AAD 认证保护。
 */
@Data
@Builder
public class CiphertextEnvelope {

    /** 固定魔数，标识信封格式版本（4 字节，大端） */
    public static final byte[] MAGIC_V1 = new byte[]{0x43, 0x52, 0x50, 0x01}; // "CRP\x01"

    /** 当前信封格式版本 */
    public static final int CURRENT_FORMAT_VERSION = 1;

    private byte[] magic;
    private String keyId;
    private int keyVersion;
    private String algorithm;
    private String mode;
    private byte[] ivNonce;
    private byte[] ciphertext;
    private byte[] authTag;
    private int envelopeFormatVersion;

    public static CiphertextEnvelope create(String keyId, int keyVersion, String algorithm,
                                            String mode, byte[] ivNonce, byte[] ciphertext, byte[] authTag) {
        return CiphertextEnvelope.builder()
                .magic(MAGIC_V1.clone())
                .keyId(keyId)
                .keyVersion(keyVersion)
                .algorithm(algorithm)
                .mode(mode)
                .ivNonce(ivNonce)
                .ciphertext(ciphertext)
                .authTag(authTag)
                .envelopeFormatVersion(CURRENT_FORMAT_VERSION)
                .build();
    }

    /**
     * 获取信封元数据，用于组装 GCM AAD（详设 D-3）
     * <p>
     * magic/key_version/algorithm/mode/iv_nonce 全部纳入 AAD，防止篡改版本号指向已销毁密钥。
     */
    public byte[] buildAad() {
        ByteBuffer buf = ByteBuffer.allocate(256);
        // magic
        buf.put(magic != null ? magic : MAGIC_V1);
        // key_id
        byte[] keyIdBytes = keyId.getBytes();
        buf.putInt(keyIdBytes.length).put(keyIdBytes);
        // key_version
        buf.putInt(keyVersion);
        // algorithm
        byte[] algoBytes = algorithm.getBytes();
        buf.putInt(algoBytes.length).put(algoBytes);
        // mode
        byte[] modeBytes = mode.getBytes();
        buf.putInt(modeBytes.length).put(modeBytes);
        // iv_nonce
        buf.putInt(ivNonce.length).put(ivNonce);
        // format version
        buf.putInt(envelopeFormatVersion);
        buf.flip();
        byte[] aad = new byte[buf.remaining()];
        buf.get(aad);
        return aad;
    }

    /**
     * 合并 ciphertext 和 authTag（GCM 模式下通常合在一起传给 HSM）
     */
    public byte[] getCiphertextWithTag() {
        if (authTag == null || authTag.length == 0) {
            return ciphertext;
        }
        byte[] result = new byte[ciphertext.length + authTag.length];
        System.arraycopy(ciphertext, 0, result, 0, ciphertext.length);
        System.arraycopy(authTag, 0, result, ciphertext.length, authTag.length);
        return result;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CiphertextEnvelope that)) return false;
        return keyVersion == that.keyVersion
                && envelopeFormatVersion == that.envelopeFormatVersion
                && Arrays.equals(magic, that.magic)
                && java.util.Objects.equals(keyId, that.keyId)
                && java.util.Objects.equals(algorithm, that.algorithm)
                && java.util.Objects.equals(mode, that.mode)
                && Arrays.equals(ivNonce, that.ivNonce)
                && Arrays.equals(ciphertext, that.ciphertext)
                && Arrays.equals(authTag, that.authTag);
    }

    @Override
    public int hashCode() {
        int result = java.util.Objects.hash(keyId, keyVersion, algorithm, mode, envelopeFormatVersion);
        result = 31 * result + Arrays.hashCode(magic);
        result = 31 * result + Arrays.hashCode(ivNonce);
        result = 31 * result + Arrays.hashCode(ciphertext);
        result = 31 * result + Arrays.hashCode(authTag);
        return result;
    }
}
