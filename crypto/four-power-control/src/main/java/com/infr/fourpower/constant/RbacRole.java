package com.infr.fourpower.constant;

/**
 * RBAC 角色枚举（详设 §7.1）
 * <p>
 * 四权分离角色矩阵定义，角色间互斥：
 * <ul>
 *   <li>W（写）⊕ E（导出）⊕ D（封存）三权互斥</li>
 *   <li>发起人 ⊕ 审批人互斥</li>
 * </ul>
 */
public enum RbacRole {

    /** 业务应用 — 可写(W)，不可查(R)/导出(E)/封存(D) */
    BUSINESS_APP("业务应用"),

    /** 审计/合规人员 — 可查(R)，不可写(W)/导出(E)/封存(D) */
    AUDIT_COMPLIANCE("审计/合规人员"),

    /** 安全管理员 — 可查(R)/封存(D)，不可写(W)/导出(E) */
    SECURITY_ADMIN("安全管理员"),

    /** 合规封存复核人 — 可审批封存(D审批)，不可发起封存 */
    SEAL_APPROVER("合规封存复核人"),

    /** 运维工程师 — 可查(R)，不可写(W)/导出(E)/封存(D) */
    OPS_ENGINEER("运维工程师"),

    /** 超级管理员 — 可查(R)/写(W)/导出(E)/封存(D)（受审计约束，非互斥豁免） */
    SUPER_ADMIN("超级管理员"),

    /** 机构/监管 — 可查(R)，不可写(W)/导出(E)/封存(D) */
    REGULATOR("机构/监管");

    private final String description;

    RbacRole(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
