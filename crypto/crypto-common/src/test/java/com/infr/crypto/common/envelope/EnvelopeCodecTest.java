package com.infr.crypto.common.envelope;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 密文信封编解码测试（详设 §12.1 crypto-service 测试要点）
 */
class EnvelopeCodecTest {

    @Test
    void encodeDecodeRoundTrip_shouldPreserveAllFields() {
        CiphertextEnvelope original = CiphertextEnvelope.create(
                "key-001", 3, "SM4", "GCM",
                new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12},
                new byte[]{0x10, 0x20, 0x30},
                new byte[]{0x11, 0x22, 0x33, 0x44}
        );

        byte[] encoded = EnvelopeCodec.encode(original);
        CiphertextEnvelope decoded = EnvelopeCodec.decode(encoded);

        assertThat(decoded).isEqualTo(original);
        assertThat(decoded.getKeyId()).isEqualTo("key-001");
        assertThat(decoded.getKeyVersion()).isEqualTo(3);
        assertThat(decoded.getAlgorithm()).isEqualTo("SM4");
        assertThat(decoded.getMode()).isEqualTo("GCM");
    }

    @Test
    void encodeDecodeBase64RoundTrip() {
        CiphertextEnvelope original = CiphertextEnvelope.create(
                "key-base64", 1, "AES-256", "GCM",
                new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12},
                new byte[]{0x10, 0x20},
                new byte[]{0x11, 0x22}
        );

        String base64 = EnvelopeCodec.encodeToBase64(original);
        CiphertextEnvelope decoded = EnvelopeCodec.decodeFromBase64(base64);

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void decode_invalidMagic_shouldThrow() {
        byte[] badMagic = new byte[]{0x00, 0x00, 0x00, 0x00};
        assertThatThrownBy(() -> EnvelopeCodec.decode(badMagic))
                .isInstanceOf(CryptoException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ENVELOPE_INVALID);
    }

    @Test
    void buildAad_shouldContainAllMetadata() {
        CiphertextEnvelope envelope = CiphertextEnvelope.create(
                "key-aad", 5, "SM4", "GCM",
                new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12},
                new byte[]{0x10},
                new byte[]{0x11}
        );

        byte[] aad = envelope.buildAad();

        // AAD 应包含 magic、keyId、keyVersion、algorithm、mode、ivNonce、formatVersion
        assertThat(aad).isNotEmpty();
        // 修改 keyVersion 后 AAD 应不同
        envelope.setKeyVersion(99);
        byte[] aad2 = envelope.buildAad();
        assertThat(aad2).isNotEqualTo(aad);
    }

    @Test
    void getCiphertextWithTag_shouldConcatCiphertextAndTag() {
        CiphertextEnvelope envelope = CiphertextEnvelope.create(
                "k", 1, "SM4", "GCM",
                new byte[12],
                new byte[]{0x01, 0x02, 0x03},
                new byte[]{0x04, 0x05}
        );

        byte[] withTag = envelope.getCiphertextWithTag();
        assertThat(withTag).hasSize(5);
        assertThat(withTag).containsExactly(0x01, 0x02, 0x03, 0x04, 0x05);
    }
}
