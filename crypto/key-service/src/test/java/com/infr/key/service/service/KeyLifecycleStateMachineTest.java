package com.infr.key.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.key.service.service.KeyLifecycleStateMachine.KeyStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 密钥生命周期状态机测试（详设 §3.3）
 */
class KeyLifecycleStateMachineTest {

    @Test
    void legalTransitions_shouldPass() {
        assertDoesNotThrow(() -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ACTIVE, KeyStatus.ROTATING));
        assertDoesNotThrow(() -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ACTIVE, KeyStatus.ARCHIVED));
        assertDoesNotThrow(() -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ACTIVE, KeyStatus.DESTROYED));
        assertDoesNotThrow(() -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ROTATING, KeyStatus.ARCHIVED));
        assertDoesNotThrow(() -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ROTATING, KeyStatus.DESTROYED));
        assertDoesNotThrow(() -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ARCHIVED, KeyStatus.DESTROYED));
    }

    @Test
    void illegalTransitions_shouldReject() {
        // Destroyed 不可恢复
        assertThrows(CryptoException.class,
                () -> KeyLifecycleStateMachine.validateTransition(KeyStatus.DESTROYED, KeyStatus.ACTIVE));
        // 不可跳级回退
        assertThrows(CryptoException.class,
                () -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ARCHIVED, KeyStatus.ACTIVE));
        // Archived 不可签名但不可回到 Active
        assertThrows(CryptoException.class,
                () -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ARCHIVED, KeyStatus.ROTATING));
        assertThrows(CryptoException.class,
                () -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ROTATING, KeyStatus.ACTIVE));
    }

    @Test
    void illegalTransition_shouldUseKeyVersionError() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> KeyLifecycleStateMachine.validateTransition(KeyStatus.ACTIVE, KeyStatus.ACTIVE));
        assertEquals(ErrorCode.KEY_VERSION_INVALID, ex.getErrorCode());
    }

    @Test
    void canEncrypt_onlyActive() {
        assertTrue(KeyLifecycleStateMachine.canEncrypt(KeyStatus.ACTIVE));
        assertFalse(KeyLifecycleStateMachine.canEncrypt(KeyStatus.ROTATING));
        assertFalse(KeyLifecycleStateMachine.canEncrypt(KeyStatus.ARCHIVED));
        assertFalse(KeyLifecycleStateMachine.canEncrypt(KeyStatus.DESTROYED));
    }

    @Test
    void canDecrypt_activeRotatingArchived() {
        assertTrue(KeyLifecycleStateMachine.canDecrypt(KeyStatus.ACTIVE));
        assertTrue(KeyLifecycleStateMachine.canDecrypt(KeyStatus.ROTATING));
        assertTrue(KeyLifecycleStateMachine.canDecrypt(KeyStatus.ARCHIVED));
        assertFalse(KeyLifecycleStateMachine.canDecrypt(KeyStatus.DESTROYED));
    }

    @Test
    void canSign_onlyActive() {
        assertTrue(KeyLifecycleStateMachine.canSign(KeyStatus.ACTIVE));
        assertFalse(KeyLifecycleStateMachine.canSign(KeyStatus.ARCHIVED));
        assertFalse(KeyLifecycleStateMachine.canSign(KeyStatus.DESTROYED));
    }

    @Test
    void canVerify_activeRotatingArchived() {
        assertTrue(KeyLifecycleStateMachine.canVerify(KeyStatus.ACTIVE));
        assertTrue(KeyLifecycleStateMachine.canVerify(KeyStatus.ROTATING));
        assertTrue(KeyLifecycleStateMachine.canVerify(KeyStatus.ARCHIVED));
        assertFalse(KeyLifecycleStateMachine.canVerify(KeyStatus.DESTROYED));
    }

    @Test
    void destroyed_rejectsEverything() {
        assertTrue(KeyLifecycleStateMachine.isDestroyed(KeyStatus.DESTROYED));
        assertFalse(KeyLifecycleStateMachine.isDestroyed(KeyStatus.ACTIVE));
    }

    @Test
    void fromString_shouldParseCaseInsensitive() {
        assertEquals(KeyStatus.ACTIVE, KeyStatus.from("Active"));
        assertEquals(KeyStatus.DESTROYED, KeyStatus.from("destroyed"));
    }

    @Test
    void fromString_unknown_shouldReject() {
        assertThrows(CryptoException.class, () -> KeyStatus.from("UNKNOWN"));
    }
}
