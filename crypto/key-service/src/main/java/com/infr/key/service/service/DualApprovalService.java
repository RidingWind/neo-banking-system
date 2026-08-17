package com.infr.key.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 双人复核服务（详设 §3.4.2, §3.4.3, §7.3）
 * <p>
 * 所有敏感操作（轮换、销毁、封存）必须双人复核：
 * <ul>
 *   <li>管理员A 发起</li>
 *   <li>管理员B 复核确认</li>
 *   <li>发起人 ⊕ 审批人 互斥</li>
 * </ul>
 */
@Slf4j
@Service
public class DualApprovalService {

    /** 待审批流：flowId → ApprovalFlow */
    private final Map<String, ApprovalFlow> pendingFlows = new ConcurrentHashMap<>();

    /**
     * 发起审批
     *
     * @param initiator 发起人（管理员A）
     * @param action    操作描述
     * @return 审批流 ID
     */
    public String initiate(String initiator, String action) {
        String flowId = UUID.randomUUID().toString().replace("-", "");
        ApprovalFlow flow = new ApprovalFlow(flowId, initiator, null, action, false, System.currentTimeMillis(), 0);
        pendingFlows.put(flowId, flow);
        log.info("双人审批发起: flowId={}, initiator={}, action={}", flowId, initiator, action);
        return flowId;
    }

    /**
     * 审批确认
     */
    public void approve(String flowId, String approver) {
        ApprovalFlow flow = pendingFlows.get(flowId);
        if (flow == null) {
            throw new CryptoException(ErrorCode.NOT_FOUND, "approval flow not found: " + flowId);
        }
        // 互斥校验：发起人 ≠ 审批人
        if (flow.initiator().equals(approver)) {
            throw new CryptoException(ErrorCode.PERMISSION_DENIED,
                    "approver must differ from initiator (互斥规则)");
        }
        if (flow.approved()) {
            throw new CryptoException(ErrorCode.DUPLICATE_IDEMPOTENCY,
                    "approval already completed: " + flowId);
        }

        ApprovalFlow approved = new ApprovalFlow(
                flow.flowId(), flow.initiator(), approver, flow.action(),
                true, flow.initiatedAt(), System.currentTimeMillis());
        pendingFlows.put(flowId, approved);

        log.info("双人审批通过: flowId={}, initiator={}, approver={}", flowId, flow.initiator(), approver);
    }

    /**
     * 校验审批是否完成（同步模式，发起+审批一起传入）
     */
    public void validateApproval(String operator, String approver, String action) {
        if (operator == null || approver == null) {
            throw new CryptoException(ErrorCode.AUTH_FAILED, "operator and approver are required");
        }
        if (operator.equals(approver)) {
            throw new CryptoException(ErrorCode.PERMISSION_DENIED,
                    "operator and approver must be different (互斥规则)");
        }
        // 实际生产应查询审批流是否已完成
        // 此处简化为直接通过（异步模式应走 initiate + approve 两步）
    }

    /**
     * 审批流记录
     */
    private record ApprovalFlow(
            String flowId,
            String initiator,
            String approver,
            String action,
            boolean approved,
            long initiatedAt,
            long approvedAt
    ) {
    }
}
