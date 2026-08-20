package com.infr.crypto.common.hsm;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * HSM 软件兜底实现测试（详设 D-2）。
 * 对应测试案例：CRYPT-TC-017/018/019/020/021/022/023/024/025/026。
 */
class SoftwareHsmGatewayTest {

    private final SoftwareHsmGateway hsm = new SoftwareHsmGateway();

    @AfterEach
    void tearDown() {
        hsm.close();
    }

    @Test
    void generateKey_sm4_aes256_sm2_returnsHandle() {
        assertThat(hsm.generateKey("SM4", "DEK")).isNotBlank();
        assertThat(hsm.generateKey("AES-256", "DEK")).isNotBlank();
        assertThat(hsm.generateKey("SM2", "SignKey")).isNotBlank();
    }

    @Test
    void generateKey_unsupportedAlgorithm_throwsAlgoDisabled() {
        assertThatThrownBy(() -> hsm.generateKey("DES", "DEK"))
                .isInstanceOf(CryptoException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ALGO_DISABLED);
    }

    @Test
    void sm4Gcm_encryptDecryptRoundTrip() {
        String handle = hsm.generateKey("SM4", "DEK");
        byte[] iv = new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
        byte[] pt = "hello-sm4".getBytes(StandardCharsets.UTF_8);
        byte[] aad = "aad".getBytes(StandardCharsets.UTF_8);
        byte[] ct = hsm.encryptSymmetric(handle, pt, iv, aad);
        assertThat(ct).isNotEqualTo(pt);
        byte[] decrypted = hsm.decryptSymmetric(handle, ct, iv, aad);
        assertThat(decrypted).containsExactly(pt);
    }

    @Test
    void aes256Gcm_encryptDecryptRoundTrip() {
        String handle = hsm.generateKey("AES-256", "DEK");
        byte[] iv = new byte[12];
        byte[] pt = "hello-aes".getBytes(StandardCharsets.UTF_8);
        byte[] ct = hsm.encryptSymmetric(handle, pt, iv, null);
        assertThat(hsm.decryptSymmetric(handle, ct, iv, null)).containsExactly(pt);
    }

    @Test
    void decrypt_aadMismatch_throwsDecryptFailed() {
        String handle = hsm.generateKey("SM4", "DEK");
        byte[] iv = new byte[12];
        byte[] pt = "data".getBytes(StandardCharsets.UTF_8);
        byte[] ct = hsm.encryptSymmetric(handle, pt, iv, "aad1".getBytes());
        assertThatThrownBy(() -> hsm.decryptSymmetric(handle, ct, iv, "aad2".getBytes()))
                .isInstanceOf(CryptoException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DECRYPT_FAILED);
    }

    @Test
    void decrypt_corruptCiphertext_throwsDecryptFailed() {
        String handle = hsm.generateKey("SM4", "DEK");
        byte[] iv = new byte[12];
        byte[] ct = hsm.encryptSymmetric(handle, "data".getBytes(), iv, null);
        ct[0] ^= 0xFF; // 篡改密文
        assertThatThrownBy(() -> hsm.decryptSymmetric(handle, ct, iv, null))
                .isInstanceOf(CryptoException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DECRYPT_FAILED);
    }

    @Test
    void sm2_signVerifyRoundTrip() {
        String handle = hsm.generateKey("SM2", "SignKey");
        byte[] data = "to-be-signed".getBytes(StandardCharsets.UTF_8);
        byte[] sig = hsm.sign(handle, data);
        assertThat(sig).isNotEmpty();
        assertThat(hsm.verify(handle, data, sig)).isTrue();
    }

    @Test
    void sm2_verifyTamperedData_returnsFalse() {
        String handle = hsm.generateKey("SM2", "SignKey");
        byte[] data = "data".getBytes(StandardCharsets.UTF_8);
        byte[] sig = hsm.sign(handle, data);
        byte[] tampered = "data2".getBytes(StandardCharsets.UTF_8);
        assertThat(hsm.verify(handle, tampered, sig)).isFalse();
    }

    /**
     * 缺陷 D-C-004 现状：verify 捕获所有异常并返回 false，吞掉系统错误。
     * 此用例验证：非法签名输入返回 false（验签失败语义）。
     * 缺陷点：公钥解析失败等系统错误也被吞为 false，未区分类型（已登记 D-C-004）。
     */
    @Test
    void sm2_verifyInvalidSignature_returnsFalse_D_C_004() {
        String handle = hsm.generateKey("SM2", "SignKey");
        byte[] data = "data".getBytes(StandardCharsets.UTF_8);
        byte[] invalidSig = new byte[]{0, 1, 2, 3};
        assertThat(hsm.verify(handle, data, invalidSig)).isFalse();
    }

    /**
     * 缺陷 D-C-005 契约不一致：proto SignRequest.algorithm 注释含 RSA-PSS，
     * 但 SoftwareHsmGateway.sign 仅支持 SM2。
     */
    @Test
    void sign_nonSm2_throwsAlgoDisabled_D_C_005() {
        String handle = hsm.generateKey("SM4", "DEK");
        assertThatThrownBy(() -> hsm.sign(handle, "data".getBytes()))
                .isInstanceOf(CryptoException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ALGO_DISABLED);
    }

    @Test
    void wrapKey_unwrapKey_roundTrip() {
        String kek = hsm.generateKey("SM4", "KEK");
        String dek = hsm.generateKey("SM4", "DEK");
        byte[] wrapped = hsm.wrapKey(dek, kek);
        assertThat(wrapped).isNotEmpty();

        String unwrapped = hsm.unwrapKey(wrapped, kek);
        // 用原 DEK 加密，用 unwrap 出的句柄解密（密钥材料应一致）
        byte[] iv = new byte[12];
        byte[] pt = "wrap-test".getBytes(StandardCharsets.UTF_8);
        byte[] ct = hsm.encryptSymmetric(dek, pt, iv, null);
        assertThat(hsm.decryptSymmetric(unwrapped, ct, iv, null)).containsExactly(pt);
    }

    @Test
    void destroyKey_thenOperate_throwsKeyNotFound() {
        String handle = hsm.generateKey("SM4", "DEK");
        hsm.destroyKey(handle);
        assertThatThrownBy(() -> hsm.encryptSymmetric(handle, new byte[]{1}, new byte[12], null))
                .isInstanceOf(CryptoException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.KEY_NOT_FOUND);
    }

    @Test
    void healthCheck_returnsTrue() {
        assertThat(hsm.healthCheck()).isTrue();
    }
}
