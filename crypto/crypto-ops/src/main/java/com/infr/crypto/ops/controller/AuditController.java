package com.infr.crypto.ops.controller;

import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.ops.common.ApiResult;
import com.infr.crypto.ops.dto.AuditLogDto;
import com.infr.crypto.ops.dto.ChainVerifyResult;
import com.infr.crypto.ops.service.AuditQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 审计控制器（详设 §9.1 审计接口）。
 * <p>
 * 提供审计日志查询、哈希链校验、审计导出功能。
 * 审计导出需双人审批（§7 审计链完整性）。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditQueryService auditQueryService;

    /**
     * 查询审计日志（详设 §9.1 GET /api/v1/audit）。
     * <p>
     * 支持按操作类型、操作人过滤，按时间倒序返回。
     *
     * @param action   操作类型（可选）
     * @param operator 操作人（可选）
     * @param limit    返回条数上限，默认 100
     * @return 统一响应，data 为 {@link AuditLogDto}
     */
    @GetMapping
    public ApiResult<AuditLogDto> queryLogs(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String operator,
            @RequestParam(defaultValue = "100") int limit) {
        AuditLogDto result = auditQueryService.queryLogs(action, operator, limit);
        return ApiResult.ok(result);
    }

    /**
     * 校验审计哈希链完整性（详设 §9.1 POST /api/v1/audit/verify-chain）。
     * <p>
     * 从创世条目开始逐条校验 prevHash → currHash 链路，
     * 发现断裂返回 AUDIT_CHAIN_BROKEN。
     *
     * @return 统一响应，data 为 {@link ChainVerifyResult}
     */
    @PostMapping("/verify-chain")
    public ApiResult<ChainVerifyResult> verifyChain() {
        log.info("审计哈希链校验");
        ChainVerifyResult result = auditQueryService.verifyChain();
        if (!result.isValid()) {
            return ApiResult.error(ErrorCode.AUDIT_CHAIN_BROKEN, result.getMessage());
        }
        return ApiResult.ok(result);
    }

    /**
     * 导出审计日志（详设 §9.1 GET /api/v1/audit/export）。
     * <p>
     * 需双人审批，请求参数中须传入 approvalId 表示已获审批通过。
     *
     * @param approvalId 审批单 ID
     * @return 统一响应，data 为审计日志全量列表
     */
    @GetMapping("/export")
    public ApiResult<List<AuditLogDto.AuditEntry>> exportLogs(
            @RequestParam(required = false) String approvalId) {
        boolean approved = approvalId != null && !approvalId.isBlank();
        if (!approved) {
            return ApiResult.error(ErrorCode.APPROVAL_REQUIRED, "审计导出需双人审批，缺少 approvalId");
        }
        List<AuditLogDto.AuditEntry> logs = auditQueryService.exportLogs(true);
        return ApiResult.ok(logs);
    }
}
