package com.infr.key.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 双人复核服务测试（详设 §3.4.2 / §3.4.3）
 */
class DualApprovalServiceTest {

    private final DualApprovalService service = new DualApprovalService();

    @Test
    void initiate_shouldReturnFlowId() {
        String flowId = service.initiate("adminA", "rotate key k1");
        assertNotNull(flowId);
        assertNotEquals("", flowId);
    }

    @Test
    void approve_withDifferentApprover_shouldSucceed() {
        String flowId = service.initiate("adminA", "destroy key k2");
        assertDoesNotThrow(() -> service.approve(flowId, "adminB"));
    }

    @Test
    void approve_sameApprover_shouldRejectMutualExclusion() {
        String flowId = service.initiate("adminA", "destroy key k2");
        CryptoException ex = assertThrows(CryptoException.class,
                () -> service.approve(flowId, "adminA"));
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.getErrorCode());
    }

    @Test
    void approve_unknownFlow_shouldReject() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> service.approve("not-exist", "adminB"));
        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void approve_twice_shouldRejectIdempotency() {
        String flowId = service.initiate("adminA", "rotate key k3");
        service.approve(flowId, "adminB");
        CryptoException ex = assertThrows(CryptoException.class,
                () -> service.approve(flowId, "adminC"));
        assertEquals(ErrorCode.DUPLICATE_IDEMPOTENCY, ex.getErrorCode());
    }

    @Test
    void validateApproval_sameOperatorApprover_shouldReject() {
        CryptoException ex = assertThrows(CryptoException.class,
                () -> service.validateApproval("adminA", "adminA", "destroy"));
        assertEquals(ErrorCode.PERMISSION_DENIED, ex.getErrorCode());
    }

    @Test
    void validateApproval_nullOperators_shouldReject() {
        assertThrows(CryptoException.class, () -> service.validateApproval(null, "adminB", "op"));
        assertThrows(CryptoException.class, () -> service.validateApproval("adminA", null, "op"));
    }

    @Test
    void validateApproval_differentOperators_shouldPass() {
        assertDoesNotThrow(() -> service.validateApproval("adminA", "adminB", "op"));
    }
}
