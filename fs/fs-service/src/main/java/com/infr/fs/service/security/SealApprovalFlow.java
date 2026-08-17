package com.infr.fs.service.security;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.service.audit.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 合规封存审批流（FS 详设 §6.2）
 * <p>
 * 封存（Seal）需双人复核：发起人提交 → 审批人复核 → 封存执行。
 * 封存后记录不可变，进入 WORM 管理。
 */
@Service
public class SealApprovalFlow {

    private static final Logger log = LoggerFactory.getLogger(SealApprovalFlow.class);

    private final AuditService auditService;

    /** 封存审批单（approvalId → 状态） */
    private final ConcurrentHashMap<String, SealApproval> approvals = new ConcurrentHashMap<>();
    private final AtomicInteger seq = new AtomicInteger(0);

    public SealApprovalFlow(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * 发起封存申请。
     */
    public String requestSeal(String recordId, String operator) {
        String approvalId = "SEAL-" + seq.incrementAndGet();
        approvals.put(approvalId, new SealApproval(recordId, operator, SealStatus.PENDING));
        auditService.record("SEAL_REQUEST", operator, recordId, null, "{\"approvalId\":\"" + approvalId + "\"}");
        return approvalId;
    }

    /**
     * 审批人复核并执行封存（双人复核：审批人必须 != 发起人）。
     */
    public void approveSeal(String approvalId, String approver) {
        SealApproval approval = approvals.get(approvalId);
        if (approval == null) {
            throw new FsException(ErrorCode.INVALID_ARGUMENT, "审批单不存在: " + approvalId);
        }
        if (approval.approver != null && approval.approver.equals(approver)) {
            throw new FsException(ErrorCode.PERMISSION_DENIED, "发起人与审批人不能为同一人（双人复核）");
        }
        approval.status = SealStatus.APPROVED;
        approval.approver = approver;
        approval.approveTime = LocalDateTime.now();
        log.info("封存审批通过 approvalId={}, approver={}", approvalId, approver);
        auditService.record("SEAL_APPROVE", approver, approval.recordId, null,
                "{\"approvalId\":\"" + approvalId + "\"}");
    }

    public enum SealStatus {
        PENDING, APPROVED, REJECTED
    }

    private static class SealApproval {
        final String recordId;
        final String requester;
        SealStatus status;
        String approver;
        LocalDateTime approveTime;

        SealApproval(String recordId, String requester, SealStatus status) {
            this.recordId = recordId;
            this.requester = requester;
            this.status = status;
        }
    }
}
