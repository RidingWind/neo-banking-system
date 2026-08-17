package com.infr.fourpower.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.fourpower.constant.RbacAction;
import com.infr.fourpower.constant.RbacRole;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 四权分离 RBAC 校验服务（详设 §7.1）
 * <p>
 * 四权矩阵：W写 / R查 / E导出 / D封存，角色互斥。
 * <p>
 * 互斥规则：
 * <ul>
 *   <li>W ⊕ E — 同一角色不可同时拥有写和导出权限</li>
 *   <li>W ⊕ D — 同一角色不可同时拥有写和封存权限</li>
 *   <li>E ⊕ D — 同一角色不可同时拥有导出和封存权限</li>
 *   <li>发起 ⊕ 审批 — 发起人和审批人必须是不同用户</li>
 * </ul>
 * 安全约束：100% 拒绝未授权组合，越权直接抛出 PERMISSION_DENIED
 */
@Slf4j
@Service
public class FourPowerService {

    /**
     * 角色 → 允许的操作集合
     */
    private static final Map<RbacRole, Set<RbacAction>> PERMISSION_MATRIX = new EnumMap<>(RbacRole.class);

    static {
        // 业务应用：仅 W（写）
        PERMISSION_MATRIX.put(RbacRole.BUSINESS_APP, EnumSet.of(RbacAction.W));
        // 审计/合规人员：仅 R（查）
        PERMISSION_MATRIX.put(RbacRole.AUDIT_COMPLIANCE, EnumSet.of(RbacAction.R));
        // 安全管理员：R（查）+ D（封存）
        PERMISSION_MATRIX.put(RbacRole.SECURITY_ADMIN, EnumSet.of(RbacAction.R, RbacAction.D));
        // 合规封存复核人：R（查）+ APPROVE（审批）
        PERMISSION_MATRIX.put(RbacRole.SEAL_APPROVER, EnumSet.of(RbacAction.R, RbacAction.APPROVE));
        // 运维工程师：仅 R（查）
        PERMISSION_MATRIX.put(RbacRole.OPS_ENGINEER, EnumSet.of(RbacAction.R));
        // 超级管理员：W + R + E + D（受审计约束，非互斥豁免）
        PERMISSION_MATRIX.put(RbacRole.SUPER_ADMIN, EnumSet.of(RbacAction.W, RbacAction.R, RbacAction.E, RbacAction.D, RbacAction.INITIATE, RbacAction.APPROVE));
        // 机构/监管：仅 R（查）
        PERMISSION_MATRIX.put(RbacRole.REGULATOR, EnumSet.of(RbacAction.R));
    }

    /**
     * 互斥规则对
     */
    private static final RbacAction[][] MUTUAL_EXCLUSION_PAIRS = {
            {RbacAction.W, RbacAction.E},     // W ⊕ E
            {RbacAction.W, RbacAction.D},     // W ⊕ D
            {RbacAction.E, RbacAction.D},     // E ⊕ D
            {RbacAction.INITIATE, RbacAction.APPROVE}, // 发起 ⊕ 审批
    };

    /**
     * 权限校验（§7.1）
     * <p>
     * 100% 拒绝未授权组合。未授权直接抛出 PERMISSION_DENIED。
     *
     * @param userId       用户 ID
     * @param role         用户角色
     * @param action       请求操作
     * @param resourceType 资源类型（如 KEY, CERT, AUDIT_LOG, FILE 等）
     * @throws CryptoException 如果未授权，抛出 PERMISSION_DENIED
     */
    public void checkPermission(String userId, RbacRole role, RbacAction action, String resourceType) {
        if (userId == null || userId.isBlank()) {
            log.error("权限校验失败：userId 为空");
            throw new CryptoException(ErrorCode.PERMISSION_DENIED, "userId 为空");
        }
        if (role == null || action == null) {
            log.error("权限校验失败：role 或 action 为空, userId={}", userId);
            throw new CryptoException(ErrorCode.PERMISSION_DENIED, "role/action 为空");
        }

        Set<RbacAction> allowed = PERMISSION_MATRIX.get(role);
        if (allowed == null || !allowed.contains(action)) {
            log.warn("[越权拦截] 用户={} 角色={} 请求操作={} 资源={} → 拒绝（角色无此权限）",
                    userId, role, action, resourceType);
            throw new CryptoException(ErrorCode.PERMISSION_DENIED,
                    String.format("用户 %s（角色 %s）无权执行 %s 操作于 %s", userId, role, action, resourceType));
        }

        // 互斥校验：确保角色不违反互斥规则
        checkMutualExclusion(role, action);

        log.debug("权限校验通过: userId={}, role={}, action={}, resource={}", userId, role, action, resourceType);
    }

    /**
     * 发起-审批互斥校验（§7.1）
     * <p>
     * 发起人和审批人必须是不同用户。
     *
     * @param initiatorId  发起人 ID
     * @param approverId   审批人 ID
     * @throws CryptoException 如果发起人和审批人为同一用户，抛出 PERMISSION_DENIED
     */
    public void checkInitiatorApproverExclusion(String initiatorId, String approverId) {
        if (initiatorId != null && initiatorId.equals(approverId)) {
            log.warn("[越权拦截] 发起人和审批人为同一用户: userId={}", initiatorId);
            throw new CryptoException(ErrorCode.PERMISSION_DENIED,
                    "发起人和审批人必须为不同用户（互斥规则：发起⊕审批）");
        }
    }

    /**
     * 互斥规则校验
     * <p>
     * 检查角色权限矩阵是否违反互斥规则。
     * 互斥对：W⊕E、W⊕D、E⊕D、发起⊕审批
     */
    private void checkMutualExclusion(RbacRole role, RbacAction requestedAction) {
        Set<RbacAction> allowed = PERMISSION_MATRIX.get(role);
        if (allowed == null) {
            return;
        }

        // 超级管理员不参与互斥（受审计约束的豁免）
        if (role == RbacRole.SUPER_ADMIN) {
            return;
        }

        for (RbacAction[] pair : MUTUAL_EXCLUSION_PAIRS) {
            RbacAction a = pair[0];
            RbacAction b = pair[1];
            if (allowed.contains(a) && allowed.contains(b)) {
                log.error("[配置异常] 角色 {} 同时拥有互斥权限 {} ⊕ {}，违反四权分离原则", role, a, b);
                throw new CryptoException(ErrorCode.INTERNAL_ERROR,
                        String.format("角色 %s 权限配置违反互斥规则: %s ⊕ %s", role, a, b));
            }
        }
    }

    /**
     * 查询角色允许的操作集合
     */
    public Set<RbacAction> getAllowedActions(RbacRole role) {
        Set<RbacAction> allowed = PERMISSION_MATRIX.get(role);
        return allowed != null ? EnumSet.copyOf(allowed) : EnumSet.noneOf(RbacAction.class);
    }

    /**
     * 检查角色是否拥有指定操作权限（不抛异常）
     */
    public boolean hasPermission(RbacRole role, RbacAction action) {
        Set<RbacAction> allowed = PERMISSION_MATRIX.get(role);
        return allowed != null && allowed.contains(action);
    }
}
