package com.infr.fs.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 传输选项
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferOptions {

    /** 超时时间（毫秒，默认 30min） */
    @Builder.Default
    private Long timeout = 30 * 60 * 1000L;

    /** 重试策略 */
    private RetryPolicy retryPolicy;

    /** 进度回调 URL（同步轮询模式） */
    private String progressUrl;

    /** 完成 Webhook URL */
    private String completeUrl;

    /** 失败 Webhook URL */
    private String failUrl;

    /** 是否启用病毒扫描 */
    @Builder.Default
    private Boolean virusScan = true;

    /** 是否启用加密 */
    @Builder.Default
    private Boolean encrypt = true;

    /**
     * 重试策略（FS 详设 §3.1）
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RetryPolicy {
        /** 最大重试次数（默认 3） */
        @Builder.Default
        private Integer maxRetries = 3;

        /** 初始退避（毫秒，默认 1s） */
        @Builder.Default
        private Long initialBackoffMs = 1000L;

        /** 最大退避（毫秒，默认 30s） */
        @Builder.Default
        private Long maxBackoffMs = 30000L;

        /** 退避倍数（默认 2.0） */
        @Builder.Default
        private Double backoffMultiplier = 2.0;
    }
}
