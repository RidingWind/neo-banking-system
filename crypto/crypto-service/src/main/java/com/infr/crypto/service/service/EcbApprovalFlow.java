package com.infr.crypto.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.audit.AuditSink;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ECB 双人审批流（详设 §2.4, AC-15）
 * <p>
 * ECB 默认拒绝；仅白名单内系统可用，且需满足：
 * <ul>
 *   <li>最高权限双人审批</li>
 *   <li>系统级强告警</li>
 *   <li>禁用时间表（≤6个月）</li>
 *   <li>每次审计</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EcbApprovalFlow {

    private final AuditSink auditSink;

    /** ECB 审批流状态：approvalId → 状态 */
    private final Map<String, EcbApproval> approvals = new ConcurrentHashMap<>();

    /** ECB 禁用截止日期（默认 6 个月后） */
    private final Instant disableDeadline = Instant.now().plusSeconds(180L * 24 * 3600);

    /**
     * 发起 ECB 使用申请
     *
     * @param systemId  申请系统 ID（必须在白名单内）
     * @param keyId     密钥 ID
     * @param reason    使用原因
     * @param operator  操作人（管理员A）
     * @return 审批 ID
     */
    public String initiateApproval(String systemId, String keyId, String reason, String operator) {
        // 校验白名单
        if (!isEcbWhitelisted(systemId)) {
            throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "system not in ECB whitelist: " + systemId);
        }
        // 校验禁用时间表
        if (Instant.now().isAfter(disableDeadline)) {
            throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "ECB usage disabled after deadline: " + disableDeadline);
        }

        String approvalId = java.util.UUID.randomUUID().toString().replace("-", "");
        EcbApproval approval = new EcbApproval(
                approvalId, systemId, keyId, reason, operator,
                null, false, Instant.now(), null);
        approvals.put(approvalId, approval);

        // 系统级强告警
        log.error("ECB_USAGE_ALERT: system={}, keyId={}, approvalId={}, reason={}",
                systemId, keyId, approvalId, reason);

        auditSink.write(new AuditSink.AuditEvent(
                "ecb_approval_initiated", keyId, null, operator,
                "ECB", "ECB", "success", 0L, null));

        return approvalId;
    }

    /**
     * 审批 ECB 使用（双人复核）
     *
     * @param approvalId 审批 ID
     * @param approver   复核人（管理员B）
     * @param approved   是否批准
     */
    public void approve(String approvalId, String approver, boolean approved) {
        EcbApproval approval = approvals.get(approvalId);
        if (approval == null) {
            throw new CryptoException(ErrorCode.NOT_FOUND, "ECB approval not found: " + approvalId);
        }
        if (approval.approved()) {
            throw new CryptoException(ErrorCode.DUPLICATE_IDEMPOTENCY,
                    "ECB approval already processed: " + approvalId);
        }

        approval = new EcbApproval(
                approval.approvalId(), approval.systemId(), approval.keyId(), approval.reason(),
                approval.operator(), approver, approved, approval.initiatedAt(), Instant.now());
        approvals.put(approvalId, approval);

        log.error("ECB_APPROVAL_RESULT: approvalId={}, approved={}, approver={}",
                approvalId, approved, approver);

        auditSink.write(new AuditSink.AuditEvent(
                "ecb_approval_result", approval.keyId(), null, approver,
                "ECB", "ECB", approved ? "approved" : "rejected", 0L, null));
    }

    /**
     * 检查 ECB 使用是否已获批准
     */
    public boolean isApproved(String systemId, String keyId) {
        return approvals.values().stream()
                .anyMatch(a -> a.systemId().equals(systemId)
                        && a.keyId().equals(keyId)
                        && a.approved()
                        && a.approver() != null);
    }

    /**
     * 获取 ECB 禁用截止时间
     */
    public Instant getDisableDeadline() {
        return disableDeadline;
    }

    private boolean isEcbWhitelisted(String systemId) {
        // ECB 白名单默认为空（详设 §5.1 ecb.whitelist）
        // 实际从 compliance 服务获取
        return false;
    }

    /**
     * ECB 审批记录
     */
    private record EcbApproval(
            String approvalId,
            String systemId,
            String keyId,
            String reason,
            String operator,
            String approver,
            boolean approved,
            Instant initiatedAt,
            Instant approvedAt
    ) {
    }
}
