package com.infr.fs.sdk;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 重试策略（指数退避）（FS 详设 §3.1）
 * <p>
 * 网络 5xx / 超时触发重试，指数退避 {@code 1s → 2s → 4s → … → 30s（封顶）}，最多 {@link #maxRetries} 次。
 * 409 DUPLICATE 属幂等命中语义，<b>不重试</b>（由上传主流程直接解包）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetryPolicy {

    /** 最大重试次数（默认 3） */
    @Builder.Default
    private int maxRetries = 3;

    /** 初始退避间隔（毫秒，默认 1s） */
    @Builder.Default
    private long initialBackoffMs = 1000L;

    /** 最大退避间隔（毫秒，默认 30s） */
    @Builder.Default
    private long maxBackoffMs = 30000L;

    /** 退避倍数（默认 2.0） */
    @Builder.Default
    private double backoffMultiplier = 2.0;

    /**
     * 计算第 {@code attempt} 次重试前的退避间隔（指数退避，封顶 {@link #maxBackoffMs}）。
     *
     * @param attempt 重试序号，从 0 开始（0 = 首次重试）
     * @return 退避毫秒数，封顶于 {@code maxBackoffMs}
     */
    public long computeBackoffMs(int attempt) {
        if (attempt <= 0) {
            return Math.min(initialBackoffMs, maxBackoffMs);
        }
        long backoff = (long) (initialBackoffMs * Math.pow(backoffMultiplier, attempt));
        return Math.min(backoff, maxBackoffMs);
    }
}
