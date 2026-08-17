package com.infr.crypto.ops.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * 审计日志查询响应（详设 §9.1 GET /api/v1/audit）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogDto {

    /** 审计日志列表 */
    private List<AuditEntry> logs;

    /** 总条数 */
    private long total;

    /**
     * 单条审计日志。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditEntry {

        /** 序号 */
        private long seq;

        /** 时间戳 */
        private Instant timestamp;

        /** 操作人 */
        private String operator;

        /** 操作类型 */
        private String action;

        /** 目标资源 */
        private String resource;

        /** 前一条哈希 */
        private String prevHash;

        /** 当前条哈希 */
        private String currHash;
    }
}
