package com.infr.compliance.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 算法/模式/用途白名单服务测试（详设 §5.1）
 */
class AlgoWhitelistServiceTest {

    private PolicyService policyService;
    private AlgoWhitelistService service;

    @BeforeEach
    void setUp() {
        policyService = mock(PolicyService.class);
        // 默认未配置策略 → 使用内置默认白名单
        when(policyService.getPolicy(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);
        service = new AlgoWhitelistService(policyService);
    }

    @Test
    void defaultAlgoWhitelist_shouldAllow() {
        assertTrue(service.isAlgoAllowed("SM2"));
        assertTrue(service.isAlgoAllowed("SM4"));
        assertTrue(service.isAlgoAllowed("AES-256"));
        assertTrue(service.isAlgoAllowed("SM3"));
        assertTrue(service.isAlgoAllowed("SHA-256"));
    }

    @Test
    void defaultAlgoWhitelist_shouldRejectDisabled() {
        assertFalse(service.isAlgoAllowed("DES"));
        assertFalse(service.isAlgoAllowed("AES-128"));
        assertFalse(service.isAlgoAllowed("RSA"));
    }

    @Test
    void defaultModeWhitelist() {
        assertTrue(service.isModeAllowed("GCM"));
        assertTrue(service.isModeAllowed("CBC"));
        assertFalse(service.isModeAllowed("ECB"));
        assertFalse(service.isModeAllowed("CTR"));
    }

    @Test
    void defaultPurposeWhitelist() {
        assertTrue(service.isPurposeAllowed("encryption"));
        assertTrue(service.isPurposeAllowed("signing"));
        assertTrue(service.isPurposeAllowed("authentication"));
        assertFalse(service.isPurposeAllowed("export"));
    }

    @Test
    void caseInsensitive() {
        assertTrue(service.isAlgoAllowed("sm4"));
        assertTrue(service.isModeAllowed("gcm"));
    }

    @Test
    void blankCandidate_shouldReject() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> service.isAlgoAllowed("  "));
        assertEquals(ErrorCode.INVALID_ARGUMENT, ex.getErrorCode());
    }

    @Test
    void configuredWhitelist_overridesDefault() {
        // 策略配置覆盖默认
        when(policyService.getPolicy("algo.whitelist")).thenReturn("SM4,SM2");
        assertTrue(service.isAlgoAllowed("SM4"));
        assertTrue(service.isAlgoAllowed("SM2"));
        assertFalse(service.isAlgoAllowed("AES-256")); // 已被覆盖移除
        assertDoesNotThrow(() -> service.isAlgoAllowed("SM4"));
    }
}
