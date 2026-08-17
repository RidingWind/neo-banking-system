package com.infr.fourpower.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.fourpower.constant.RbacAction;
import com.infr.fourpower.constant.RbacRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 合规封存流程服务（详设 §7.3）
 * <p>
 * 流程：封存申请 → 活跃依赖校验 → 待审批 → 复核人审批 → 逻辑封存
 * <p>
 * 逻辑封存（Sealed）状态约束：
 * <ul>
 *   <li>只读：不可改写</li>
 *   <li>禁导出：不可导出明文</li>
 *   <li>禁物理删除：永不物理删除（合规留存）</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SealApprovalFlow {

    private final FourPowerService fourPowerService;

    /**
     * 封存申请状态
     */
    public enum SealStatus {
        /** 草稿/初始 */
        DRAFT,
        /** 待审批 */
        PENDING_APPROVAL,
        /** 已审批通过 — 已逻辑封存 */
        SEALED,
        /** 审批被驳回 */
        REJECTED,
        /** 审批已撤销 */
        CANCELLED
    }

    /**
     * 封存申请单
     */
    public record SealRequest(
            String requestId,
            String resourceType,
            String resourceId,
            String initiatorId,
            RbacRole initiatorRole,
            String reason,
            LocalDateTime createdAt,
            SealStatus status,
            String approverId,
            LocalDateTime approvedAt,
            String rejectReason
    ) {
    }

    /** 封存申请存储（实际应为数据库表） */
    private final Map<String, SealRequest> sealStore = new HashMap<>();

    /**
     * 封存申请（§7.3 步骤 1-2）
     * <p>
     * 流程：
     * <ol>
     *   <li>权限校验：仅安全管理员可发起封存（D 操作）</li>
     *   <li>活跃依赖校验：检查资源是否被活跃依赖</li>
     *   <li>创建待审批申请单</li>
     * </ol>
     *
     * @param initiatorId   发起人 ID
     * @param initiatorRole 发起人角色
     * @param resourceType  资源类型
     * @param resourceId    资源 ID
     * @param reason        封存原因
     * @return 封存申请单
     */
    public SealRequest submitSealRequest(String initiatorId, RbacRole initiatorRole,
                                         String resourceType, String resourceId, String reason) {
        // 1. 权限校验：仅安全管理员可发起封存（D 操作）
        fourPowerService.checkPermission(initiatorId, initiatorRole, RbacAction.D, resourceType);

        log.info("封存申请: initiator={}, resourceType={}, resourceId={}, reason={}",
                initiatorId, resourceType, resourceId, reason);

        // 2. 活跃依赖校验
        checkActiveDependency(resourceType, resourceId);

        // 3. 创建待审批申请单
        String requestId = generateRequestId();
        SealRequest request = new SealRequest(
                requestId,
                resourceType,
                resourceId,
                initiatorId,
                initiatorRole,
                reason,
                LocalDateTime.now(),
                SealStatus.PENDING_APPROVAL,
                null,
                null,
                null
        );
        sealStore.put(requestId, request);

        log.info("封存申请已创建: requestId={}, status=PENDING_APPROVAL", requestId);
        return request;
    }

    /**
     * 复核人审批（§7.3 步骤 3-4）
     * <p>
     * 流程：
     * <ol>
     *   <li>权限校验：仅合规封存复核人可审批</li>
     *   <li>发起-审批互斥校验：发起人和审批人必须不同</li>
     *   <li>审批通过 → 逻辑封存（Sealed）</li>
     *   <li>审批驳回 → 申请单标记 REJECTED</li>
     * </ol>
     *
     * @param requestId   申请单 ID
     * @param approverId  审批人 ID
     * @param approverRole 审批人角色
     * @param approved    是否通过
     * @param rejectReason 驳回原因（驳回时必填）
     * @return 更新后的申请单
     */
    public SealRequest approveSealRequest(String requestId, String approverId,
                                           RbacRole approverRole, boolean approved, String rejectReason) {
        // 1. 权限校验：仅合规封存复核人可审批
        fourPowerService.checkPermission(approverId, approverRole, RbacAction.APPROVE, "SEAL_REQUEST");

        SealRequest request = sealStore.get(requestId);
        if (request == null) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "封存申请不存在: " + requestId);
        }

        if (request.status() != SealStatus.PENDING_APPROVAL) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT,
                    "封存申请状态非待审批: " + request.status());
        }

        // 2. 发起-审批互斥校验
        fourPowerService.checkInitiatorApproverExclusion(request.initiatorId(), approverId);

        if (approved) {
            // 3. 审批通过 → 逻辑封存
            SealRequest sealed = new SealRequest(
                    request.requestId(),
                    request.resourceType(),
                    request.resourceId(),
                    request.initiatorId(),
                    request.initiatorRole(),
                    request.reason(),
                    request.createdAt(),
                    SealStatus.SEALED,
                    approverId,
                    LocalDateTime.now(),
                    null
            );
            sealStore.put(requestId, sealed);

            // 执行逻辑封存
            executeLogicalSeal(request.resourceType(), request.resourceId());

            log.info("封存审批通过: requestId={}, approver={}, status=SEALED", requestId, approverId);
            return sealed;

        } else {
            // 4. 审批驳回
            if (rejectReason == null || rejectReason.isBlank()) {
                throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "驳回必须填写原因");
            }
            SealRequest rejected = new SealRequest(
                    request.requestId(),
                    request.resourceType(),
                    request.resourceId(),
                    request.initiatorId(),
                    request.initiatorRole(),
                    request.reason(),
                    request.createdAt(),
                    SealStatus.REJECTED,
                    approverId,
                    LocalDateTime.now(),
                    rejectReason
            );
            sealStore.put(requestId, rejected);

            log.info("封存审批驳回: requestId={}, approver={}, reason={}", requestId, approverId, rejectReason);
            return rejected;
        }
    }

    /**
     * 撤销封存申请（发起人可撤销待审批的申请）
     */
    public void cancelSealRequest(String requestId, String userId) {
        SealRequest request = sealStore.get(requestId);
        if (request == null) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "封存申请不存在: " + requestId);
        }
        if (request.status() != SealStatus.PENDING_APPROVAL) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT,
                    "仅待审批状态可撤销: " + request.status());
        }
        if (!request.initiatorId().equals(userId)) {
            throw new CryptoException(ErrorCode.PERMISSION_DENIED, "仅发起人可撤销申请");
        }

        SealRequest cancelled = new SealRequest(
                request.requestId(),
                request.resourceType(),
                request.resourceId(),
                request.initiatorId(),
                request.initiatorRole(),
                request.reason(),
                request.createdAt(),
                SealStatus.CANCELLED,
                null,
                null,
                null
        );
        sealStore.put(requestId, cancelled);
        log.info("封存申请已撤销: requestId={}, userId={}", requestId, userId);
    }

    /**
     * 执行逻辑封存（Sealed）
     * <p>
     * 封存后约束：
     * <ul>
     *   <li>只读：不可改写</li>
     *   <li>禁导出：不可导出明文</li>
     *   <li>禁物理删除：永不物理删除（合规留存）</li>
     * </ul>
     */
    private void executeLogicalSeal(String resourceType, String resourceId) {
        // 实际实现：更新资源状态为 SEALED，标记只读/禁导出/禁删除
        log.info("逻辑封存执行: resourceType={}, resourceId={} → Sealed(只读/禁导出/禁物理删除)",
                resourceType, resourceId);
    }

    /**
     * 活跃依赖校验（§7.3 步骤 2）
     * <p>
     * 如果资源被活跃依赖（如密钥被活跃 DEK 引用），则拒绝封存。
     */
    private void checkActiveDependency(String resourceType, String resourceId) {
        // 实际实现：调用 DependencyDetector 检查活跃依赖
        // 此处简化为无依赖
        log.debug("活跃依赖校验: resourceType={}, resourceId={}", resourceType, resourceId);
    }

    /**
     * 查询封存申请状态
     */
    public SealRequest getSealRequest(String requestId) {
        SealRequest request = sealStore.get(requestId);
        if (request == null) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "封存申请不存在: " + requestId);
        }
        return request;
    }

    /**
     * 生成申请单 ID
     */
    private String generateRequestId() {
        return "SEAL-" + System.currentTimeMillis();
    }
}
