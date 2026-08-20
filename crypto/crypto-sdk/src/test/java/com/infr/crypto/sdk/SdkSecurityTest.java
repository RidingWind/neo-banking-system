package com.infr.crypto.sdk;

import com.infr.crypto.common.envelope.CiphertextEnvelope;
import com.infr.crypto.common.envelope.EnvelopeCodec;
import com.infr.crypto.common.error.CryptoException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * SDK 安全校验测试（详设 L-3/L-4）。
 * 对应测试案例：CRYPT-TC-010/011/012/013/015/016。
 */
class SdkSecurityTest {

    private String validEnvelopeBase64() {
        CiphertextEnvelope env = CiphertextEnvelope.builder()
                .magic(CiphertextEnvelope.MAGIC_V1.clone())
                .keyId("k-1")
                .keyVersion(1)
                .algorithm("SM4")
                .mode("GCM")
                .ivNonce(new byte[12])
                .ciphertext(new byte[]{1, 2, 3})
                .authTag(new byte[16])
                .envelopeFormatVersion(1)
                .build();
        return EnvelopeCodec.encodeToBase64(env);
    }

    @Test
    void validateEnvelope_valid_shouldPass() {
        CiphertextEnvelope env = SdkSecurity.validateEnvelope(validEnvelopeBase64());
        assertThat(env.getKeyId()).isEqualTo("k-1");
        assertThat(env.getIvNonce()).hasSize(12);
    }

    @Test
    void validateEnvelope_magicTooShort_shouldThrow_D_C_008() {
        // D-C-008: SdkSecurity.validateEnvelope 第 33 行的 magic 长度校验是死代码——
        // 第 31 行 EnvelopeCodec.decodeFromBase64 在 magic 无效时已抛 "invalid magic: xxx"，
        // 永远不会到达 "invalid magic length" 分支。同时 encode 不校验 magic 长度，
        // 传入 2 字节 magic 被 0 填充为 4 字节，decode 报内容错误而非长度错误。
        CiphertextEnvelope env = CiphertextEnvelope.builder()
                .magic(new byte[]{0x43, 0x52})
                .keyId("k").keyVersion(1).algorithm("SM4").mode("GCM")
                .ivNonce(new byte[12]).ciphertext(new byte[]{1}).envelopeFormatVersion(1)
                .build();
        String b64 = EnvelopeCodec.encodeToBase64(env);
        // 当前实际行为：decode 阶段抛 "invalid magic: 43520000"（内容错误），而非 "invalid magic length"（长度错误）
        assertThatThrownBy(() -> SdkSecurity.validateEnvelope(b64))
                .isInstanceOf(CryptoException.class)
                .hasMessageContaining("invalid magic");
        // 验证死代码：永远不会抛 "invalid magic length"
        assertThatThrownBy(() -> SdkSecurity.validateEnvelope(b64))
                .isInstanceOf(CryptoException.class)
                .satisfies(t -> assertThat(t.getMessage()).doesNotContain("invalid magic length"));
    }

    @Test
    void validateEnvelope_blankKeyId_shouldThrow() {
        CiphertextEnvelope env = CiphertextEnvelope.builder()
                .magic(CiphertextEnvelope.MAGIC_V1.clone())
                .keyId("  ")
                .keyVersion(1).algorithm("SM4").mode("GCM")
                .ivNonce(new byte[12]).ciphertext(new byte[]{1}).envelopeFormatVersion(1)
                .build();
        String b64 = EnvelopeCodec.encodeToBase64(env);
        assertThatThrownBy(() -> SdkSecurity.validateEnvelope(b64))
                .isInstanceOf(CryptoException.class)
                .hasMessageContaining("missing keyId");
    }

    @Test
    void validateEnvelope_blankAlgorithm_shouldThrow() {
        CiphertextEnvelope env = CiphertextEnvelope.builder()
                .magic(CiphertextEnvelope.MAGIC_V1.clone())
                .keyId("k").keyVersion(1).algorithm("").mode("GCM")
                .ivNonce(new byte[12]).ciphertext(new byte[]{1}).envelopeFormatVersion(1)
                .build();
        String b64 = EnvelopeCodec.encodeToBase64(env);
        assertThatThrownBy(() -> SdkSecurity.validateEnvelope(b64))
                .isInstanceOf(CryptoException.class)
                .hasMessageContaining("missing algorithm");
    }

    @Test
    void validateEnvelope_wrongIvNonceLength_shouldThrow() {
        CiphertextEnvelope env = CiphertextEnvelope.builder()
                .magic(CiphertextEnvelope.MAGIC_V1.clone())
                .keyId("k").keyVersion(1).algorithm("SM4").mode("GCM")
                .ivNonce(new byte[8])
                .ciphertext(new byte[]{1}).envelopeFormatVersion(1)
                .build();
        String b64 = EnvelopeCodec.encodeToBase64(env);
        assertThatThrownBy(() -> SdkSecurity.validateEnvelope(b64))
                .isInstanceOf(CryptoException.class)
                .hasMessageContaining("invalid ivNonce length");
    }

    @Test
    void safeLog_shouldNotContainPlaintextOrCiphertext() {
        String log = SdkSecurity.safeLog("encrypt", "k-1", 3);
        assertThat(log).contains("op=encrypt").contains("keyId=k-1").contains("v=3");
        assertThat(log).doesNotContain("plaintext").doesNotContain("ciphertext");
    }

    @Test
    void envelopeHelper_extractFields() {
        String b64 = validEnvelopeBase64();
        assertThat(EnvelopeHelper.extractKeyId(b64)).isEqualTo("k-1");
        assertThat(EnvelopeHelper.extractKeyVersion(b64)).isEqualTo(1);
        assertThat(EnvelopeHelper.extractAlgorithm(b64)).isEqualTo("SM4");
    }
}
