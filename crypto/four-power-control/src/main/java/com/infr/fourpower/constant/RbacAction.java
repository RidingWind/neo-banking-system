package com.infr.fourpower.constant;

/**
 * RBAC 操作枚举（详设 §7.1）
 * <p>
 * 四权矩阵：W写 / R查 / E导出 / D封存
 * <ul>
 *   <li>W（Write）— 写入/修改/创建</li>
 *   <li>R（Read）— 查询/读取</li>
 *   <li>E（Export）— 导出/下载明文</li>
 *   <li>D（Seal/Destroy）— 封存/销毁</li>
 * </ul>
 * 互斥规则：W⊕E、W⊕D、E⊕D、发起⊕审批
 */
public enum RbacAction {

    /** 写 — 写入/修改/创建 */
    W("写"),

    /** 查 — 查询/读取 */
    R("查"),

    /** 导出 — 导出/下载明文 */
    E("导出"),

    /** 封存 — 封存/销毁 */
    D("封存"),

    /** 发起 — 发起审批流程（用于互斥校验） */
    INITIATE("发起"),

    /** 审批 — 审批操作（用于互斥校验） */
    APPROVE("审批");

    private final String description;

    RbacAction(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
