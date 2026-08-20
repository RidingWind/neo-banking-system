package com.infr.crypto.common.envelope;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 密文信封编解码测试（详设 §8.6）。
 * 对应测试案例：CRYPT-TC-001/002/003/005/006/007/008/009。
 */
class EnvelopeCodecTest {

    private CiphertextEnvelope sampleEnvelope() {
        return CiphertextEnvelope.builder()
                .magic(CiphertextEnvelope.MAGIC_V1.clone())
                .keyId("k-001")
                .keyVersion(3)
                .algorithm("SM4")
                .mode("GCM")
                .ivNonce(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})
                .ciphertext(new byte[]{0xA, 0xB, 0xC})
                .authTag(new byte[16])
                .envelopeFormatVersion(CiphertextEnvelope.CURRENT_FORMAT_VERSION)
                .build();
    }

    @Test
    void encodeDecodeRoundTrip_shouldPreserveAllFields() {
        CiphertextEnvelope env = sampleEnvelope();
        byte[] bytes = EnvelopeCodec.encode(env);
        CiphertextEnvelope decoded = EnvelopeCodec.decode(bytes);

        assertThat(decoded.getKeyId()).isEqualTo("k-001");
        assertThat(decoded.getKeyVersion()).isEqualTo(3);
        assertThat(decoded.getAlgorithm()).isEqualTo("SM4");
        assertThat(decoded.getMode()).isEqualTo("GCM");
        assertThat(decoded.getIvNonce()).containsExactly(env.getIvNonce());
        assertThat(decoded.getCiphertext()).containsExactly(env.getCiphertext());
        assertThat(decoded.getAuthTag()).containsExactly(env.getAuthTag());
        assertThat(decoded.getEnvelopeFormatVersion()).isEqualTo(1);
        assertThat(decoded.getMagic()).containsExactly(CiphertextEnvelope.MAGIC_V1);
    }

    @Test
    void base64RoundTrip_shouldPreserveFields() {
        CiphertextEnvelope env = sampleEnvelope();
        String b64 = EnvelopeCodec.encodeToBase64(env);
        CiphertextEnvelope decoded = EnvelopeCodec.decodeFromBase64(b64);
        assertThat(decoded).isEqualTo(env);
    }

    @Test
    void encodeNullEnvelope_shouldThrowEnvelopeInvalid() {
        assertThatThrownBy(() -> EnvelopeCodec.encode(null))
                .isInstanceOf(CryptoException.class)
                .hasMessageContaining("envelope is null");
    }

    /**
     * 缺陷 D-C-001 复现：encode 未校验 keyId/algorithm/mode 非空，直接 getBytes() 导致 NPE。
     * 期望：抛 ENVELOPE_INVALID；现状：抛 NullPointerException。
     * 待修复后，本用例应断言 CryptoException(ENVELOPE_INVALID)。
     */
    @Test
    void encodeNullKeyId_currentBehaviorThrowsNpe_D_C_001() {
        CiphertextEnvelope env = CiphertextEnvelope.builder()
                .magic(CiphertextEnvelope.MAGIC_V1.clone())
                .keyId(null)
                .algorithm("SM4")
                .mode("GCM")
                .ivNonce(new byte[12])
                .ciphertext(new byte[]{1})
                .envelopeFormatVersion(1)
                .build();
        // 现状：NPE（getKeyId().getBytes()）。缺陷登记于 03-缺陷清单 D-C-001
        assertThatThrownBy(() -> EnvelopeCodec.encode(env))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void encodeNullAlgorithm_currentBehaviorThrowsNpe_D_C_001() {
        CiphertextEnvelope env = CiphertextEnvelope.builder()
                .magic(CiphertextEnvelope.MAGIC_V1.clone())
                .keyId("k")
                .algorithm(null)
                .mode("GCM")
                .ivNonce(new byte[12])
                .ciphertext(new byte[]{1})
                .envelopeFormatVersion(1)
                .build();
        assertThatThrownBy(() -> EnvelopeCodec.encode(env))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void decodeNull_shouldThrowEnvelopeInvalid() {
        assertThatThrownBy(() -> EnvelopeCodec.decode(null))
                .isInstanceOf(CryptoException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ENVELOPE_INVALID);
    }

    @Test
    void decodeTooShort_shouldThrowEnvelopeInvalid() {
        assertThatThrownBy(() -> EnvelopeCodec.decode(new byte[3]))
                .isInstanceOf(CryptoException.class);
    }

    @Test
    void decodeInvalidMagic_shouldThrowEnvelopeInvalid() {
        CiphertextEnvelope env = sampleEnvelope();
        byte[] bytes = EnvelopeCodec.encode(env);
        // 篡改 magic 为非法
        bytes[0] = 0x00;
        assertThatThrownBy(() -> EnvelopeCodec.decode(bytes))
                .isInstanceOf(CryptoException.class)
                .hasMessageContaining("invalid magic");
    }

    /**
     * 缺陷 D-C-002 复现：isValidMagic 仅校验前 3 字节 "CRP"，第 4 字节任意。
     * 现状：CRP + 0x00 / 0xFF 均校验通过。
     */
    @Test
    void decodeMagicOnlyFirst3BytesValidated_D_C_002() {
        for (byte b : new byte[]{0x00, 0x01, (byte) 0xFF}) {
            CiphertextEnvelope env = sampleEnvelope();
            byte[] magic = new byte[]{0x43, 0x52, 0x50, b};
            env.setMagic(magic);
            byte[] bytes = EnvelopeCodec.encode(env);
            // 现状：不抛异常，第 4 字节未校验
            CiphertextEnvelope decoded = EnvelopeCodec.decode(bytes);
            assertThat(decoded.getMagic()).containsExactly(magic);
        }
    }

    @Test
    void decodeAuthTagEmpty_shouldBecomeNull() {
        CiphertextEnvelope env = sampleEnvelope();
        env.setAuthTag(null);
        byte[] bytes = EnvelopeCodec.encode(env);
        CiphertextEnvelope decoded = EnvelopeCodec.decode(bytes);
        assertThat(decoded.getAuthTag()).isNull();
    }

    @Test
    void decodeInvalidLengthPrefix_shouldThrow() {
        CiphertextEnvelope env = sampleEnvelope();
        byte[] bytes = EnvelopeCodec.encode(env);
        // 篡改 keyId 长度前缀为超大值
        bytes[4] = 0x7F;
        bytes[5] = (byte) 0xFF;
        bytes[6] = (byte) 0xFF;
        bytes[7] = (byte) 0xFF;
        assertThatThrownBy(() -> EnvelopeCodec.decode(bytes))
                .isInstanceOf(CryptoException.class)
                .hasMessageContaining("invalid length prefix");
    }
}
