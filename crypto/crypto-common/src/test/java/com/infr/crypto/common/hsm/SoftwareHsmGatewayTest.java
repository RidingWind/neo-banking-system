package com.infr.crypto.common.hsm;

import com.infr.crypto.common.envelope.CiphertextEnvelope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * SoftwareHsmGateway 测试（详设 §12.1 crypto-service 测试要点）
 * <p>
 * 覆盖：加解密往返、签名验签、密钥包装/解包、密钥销毁。
 */
class SoftwareHsmGatewayTest {

    private SoftwareHsmGateway hsm;

    @BeforeEach
    void setUp() {
        hsm = new SoftwareHsmGateway();
    }

    @AfterEach
    void tearDown() {
        if (hsm != null) {
            hsm.close();
        }
    }

    @Test
    void encryptDecryptSymmetric_sm4Gcm_shouldRoundTrip() {
        String keyHandle = hsm.generateKey("SM4", "DEK");
        byte[] plaintext = "Hello, 国密 SM4-GCM!".getBytes();
        byte[] ivNonce = new NonceGenerator().generate(keyHandle);
        byte[] aad = "envelope-metadata".getBytes();

        byte[] encrypted = hsm.encryptSymmetric(keyHandle, plaintext, ivNonce, aad);
        byte[] decrypted = hsm.decryptSymmetric(keyHandle, encrypted, ivNonce, aad);

        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    void encryptDecryptSymmetric_aes256Gcm_shouldRoundTrip() {
        String keyHandle = hsm.generateKey("AES-256", "DEK");
        byte[] plaintext = "AES-256-GCM test data".getBytes();
        byte[] ivNonce = new NonceGenerator().generate(keyHandle);

        byte[] encrypted = hsm.encryptSymmetric(keyHandle, plaintext, ivNonce, null);
        byte[] decrypted = hsm.decryptSymmetric(keyHandle, encrypted, ivNonce, null);

        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    void decrypt_aadMismatch_shouldFail() {
        String keyHandle = hsm.generateKey("SM4", "DEK");
        byte[] plaintext = "tamper test".getBytes();
        byte[] ivNonce = new NonceGenerator().generate(keyHandle);
        byte[] aad = "original-aad".getBytes();

        byte[] encrypted = hsm.encryptSymmetric(keyHandle, plaintext, ivNonce, aad);

        // 篡改 AAD
        byte[] wrongAad = "tampered-aad".getBytes();
        assertThatThrownBy(() -> hsm.decryptSymmetric(keyHandle, encrypted, ivNonce, wrongAad))
                .isInstanceOf(com.infr.crypto.common.error.CryptoException.class);
    }

    @Test
    void signVerify_sm2_shouldRoundTrip() {
        String keyHandle = hsm.generateKey("SM2", "SignKey");
        byte[] data = "message to sign".getBytes();

        byte[] signature = hsm.sign(keyHandle, data);
        boolean valid = hsm.verify(keyHandle, data, signature);

        assertThat(valid).isTrue();
    }

    @Test
    void verify_tamperedSignature_shouldReturnFalse() {
        String keyHandle = hsm.generateKey("SM2", "SignKey");
        byte[] data = "message to sign".getBytes();
        byte[] signature = hsm.sign(keyHandle, data);

        // 篡改签名
        signature[0] ^= 0x01;
        boolean valid = hsm.verify(keyHandle, data, signature);

        assertThat(valid).isFalse();
    }

    @Test
    void wrapUnwrapKey_shouldReconstructDek() {
        String kekHandle = hsm.generateKey("SM4", "KEK");
        String dekHandle = hsm.generateKey("SM4", "DEK");

        byte[] wrapped = hsm.wrapKey(dekHandle, kekHandle);
        String unwrappedHandle = hsm.unwrapKey(wrapped, kekHandle);

        // 用解包后的 DEK 加密，再用原 DEK 解密（验证密钥一致性）
        byte[] plaintext = "wrap/unwrap test".getBytes();
        byte[] ivNonce = new NonceGenerator().generate(dekHandle);
        byte[] encrypted = hsm.encryptSymmetric(unwrappedHandle, plaintext, ivNonce, null);
        byte[] decrypted = hsm.decryptSymmetric(dekHandle, encrypted, ivNonce, null);

        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    void destroyKey_shouldClearKeyMaterial() {
        String keyHandle = hsm.generateKey("SM4", "DEK");
        hsm.destroyKey(keyHandle);

        assertThatThrownBy(() -> hsm.encryptSymmetric(keyHandle, new byte[1], new byte[12], null))
                .isInstanceOf(com.infr.crypto.common.error.CryptoException.class)
                .extracting("errorCode")
                .isEqualTo(com.infr.crypto.common.error.ErrorCode.KEY_NOT_FOUND);
    }

    @Test
    void healthCheck_shouldReturnTrue() {
        assertThat(hsm.healthCheck()).isTrue();
    }
}
