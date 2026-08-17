package com.infr.crypto.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 策略校验器测试（详设 §2.3 ③ / §5.1 白名单）
 */
class PolicyValidatorTest {

    private final PolicyValidator validator = new PolicyValidator();

    @Test
    void allowedAlgorithm_shouldPass() {
        assertDoesNotThrow(() -> validator.validateAlgoPurpose("SM4", "GCM", "encryption"));
        assertDoesNotThrow(() -> validator.validateAlgoPurpose("AES-256", "CBC", "encryption"));
        assertDoesNotThrow(() -> validator.validateAlgoPurpose("SM2", null, "signing"));
        assertDoesNotThrow(() -> validator.validateAlgoPurpose("SM3", null, "authentication"));
    }

    @Test
    void disabledAlgorithm_shouldReject() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> validator.validateAlgoPurpose("DES", "CBC", "encryption"));
        assertEquals(ErrorCode.ALGO_DISABLED, ex.getErrorCode());
    }

    @Test
    void ecbMode_shouldReject() {
        // ECB 不在白名单（AC-15）
        CryptoException ex = assertThrows(CryptoException.class,
                () -> validator.validateAlgoPurpose("SM4", "ECB", "encryption"));
        assertEquals(ErrorCode.ALGO_DISABLED, ex.getErrorCode());
    }

    @Test
    void unknownMode_shouldReject() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> validator.validateAlgoPurpose("SM4", "CTR", "encryption"));
        assertEquals(ErrorCode.MODE_NOT_ALLOWED, ex.getErrorCode());
    }

    @Test
    void disabledPurpose_shouldReject() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> validator.validateAlgoPurpose("SM4", "GCM", "export"));
        assertEquals(ErrorCode.PURPOSE_MISMATCH, ex.getErrorCode());
    }

    @Test
    void caseInsensitive_shouldPass() {
        assertDoesNotThrow(() -> validator.validateAlgoPurpose("sm4", "gcm", "Encryption"));
    }

    @Test
    void oneKeyOnePurpose_match() {
        assertDoesNotThrow(() -> validator.validateOneKeyOnePurpose("k1", "encryption", "encryption"));
    }

    @Test
    void oneKeyOnePurpose_mismatch() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> validator.validateOneKeyOnePurpose("k1", "encryption", "signing"));
        assertEquals(ErrorCode.PURPOSE_MISMATCH, ex.getErrorCode());
    }

    @Test
    void oneKeyOnePurpose_nullKeyPurpose() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> validator.validateOneKeyOnePurpose("k1", "encryption", null));
        assertEquals(ErrorCode.PURPOSE_MISMATCH, ex.getErrorCode());
    }
}
