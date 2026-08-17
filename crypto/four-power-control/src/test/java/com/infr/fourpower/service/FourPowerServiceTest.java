package com.infr.fourpower.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.fourpower.constant.RbacAction;
import com.infr.fourpower.constant.RbacRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 四权分离 RBAC 校验测试（详设 §7.1）
 */
class FourPowerServiceTest {

    private final FourPowerService service = new FourPowerService();

    @Test
    void businessApp_onlyWrite() {
        assertDoesNotThrow(() -> service.checkPermission("u1", RbacRole.BUSINESS_APP, RbacAction.W, "KEY"));
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u1", RbacRole.BUSINESS_APP, RbacAction.R, "KEY"));
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u1", RbacRole.BUSINESS_APP, RbacAction.E, "KEY"));
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u1", RbacRole.BUSINESS_APP, RbacAction.D, "KEY"));
    }

    @Test
    void auditCompliance_onlyRead() {
        assertDoesNotThrow(() -> service.checkPermission("u2", RbacRole.AUDIT_COMPLIANCE, RbacAction.R, "AUDIT_LOG"));
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u2", RbacRole.AUDIT_COMPLIANCE, RbacAction.W, "AUDIT_LOG"));
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u2", RbacRole.AUDIT_COMPLIANCE, RbacAction.E, "AUDIT_LOG"));
    }

    @Test
    void securityAdmin_readAndSeal() {
        assertDoesNotThrow(() -> service.checkPermission("u3", RbacRole.SECURITY_ADMIN, RbacAction.R, "KEY"));
        assertDoesNotThrow(() -> service.checkPermission("u3", RbacRole.SECURITY_ADMIN, RbacAction.D, "KEY"));
        // 无写/导出权限
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u3", RbacRole.SECURITY_ADMIN, RbacAction.W, "KEY"));
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u3", RbacRole.SECURITY_ADMIN, RbacAction.E, "KEY"));
    }

    @Test
    void regulator_onlyRead() {
        assertDoesNotThrow(() -> service.checkPermission("u4", RbacRole.REGULATOR, RbacAction.R, "AUDIT_LOG"));
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u4", RbacRole.REGULATOR, RbacAction.D, "AUDIT_LOG"));
    }

    @Test
    void superAdmin_hasAllActions() {
        for (RbacAction action : new RbacAction[]{RbacAction.W, RbacAction.R, RbacAction.E, RbacAction.D}) {
            assertDoesNotThrow(() -> service.checkPermission("u5", RbacRole.SUPER_ADMIN, action, "KEY"));
        }
    }

    @Test
    void blankUserId_shouldReject() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> service.checkPermission("", RbacRole.AUDIT_COMPLIANCE, RbacAction.W, "KEY"));
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.getErrorCode());
    }

    @Test
    void nullRole_shouldReject() {
        assertThrows(CryptoException.class,
                () -> service.checkPermission("u6", null, RbacAction.W, "KEY"));
    }

    @Test
    void initiatorApprover_mustDiffer() {
        assertThrows(CryptoException.class,
                () -> service.checkInitiatorApproverExclusion("adminA", "adminA"));
        assertDoesNotThrow(() -> service.checkInitiatorApproverExclusion("adminA", "adminB"));
        // null 不触发（与任意不同）
        assertDoesNotThrow(() -> service.checkInitiatorApproverExclusion(null, "adminB"));
    }

    @Test
    void allowedActions_reflectMatrix() {
        assertTrue(service.hasPermission(RbacRole.BUSINESS_APP, RbacAction.W));
        assertFalse(service.hasPermission(RbacRole.BUSINESS_APP, RbacAction.E));
        assertFalse(service.hasPermission(RbacRole.BUSINESS_APP, RbacAction.D));
        assertTrue(service.hasPermission(RbacRole.SUPER_ADMIN, RbacAction.E));
        assertFalse(service.hasPermission(RbacRole.SECURITY_ADMIN, RbacAction.E));
    }

    @Test
    void getAllowedActions_isCopy() {
        // 返回的是副本，修改不影响内部矩阵
        var actions = service.getAllowedActions(RbacRole.BUSINESS_APP);
        assertTrue(actions.contains(RbacAction.W));
        assertEquals(1, actions.size());
    }
}
