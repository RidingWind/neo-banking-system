package com.infr.fs.sdk;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

/**
 * 轮询工具（FS 详设 §3.1）
 * <p>
 * 以 interval 轮询状态直至命中终态（SUCCESS / FAILED），超时抛 {@link TimeoutException}。
 */
public final class PollingUtil {

    private PollingUtil() {
    }

    /**
     * 轮询直至条件命中终态或超时。
     *
     * @param interval 轮询间隔（毫秒，默认 2000）
     * @param maxWait  最大等待时长（毫秒）
     * @param poll     单次轮询回调，返回任务快照；为 null 表示未达终态（继续轮询）
     * @param terminal 终态判定谓词
     * @param <T>      任务快照类型
     * @return 命中终态的快照
     * @throws TimeoutException 超时
     * @throws InterruptedException 线程被中断
     */
    public static <T> T pollUntilTerminal(long interval, long maxWait,
                                          PollingFunc<T> poll, Predicate<T> terminal)
            throws TimeoutException, InterruptedException {
        long deadline = System.currentTimeMillis() + maxWait;
        long sleepMs = Math.max(interval > 0 ? interval : 2000L, 1L);

        while (true) {
            T snapshot = poll.poll();
            if (snapshot != null && terminal.test(snapshot)) {
                return snapshot;
            }
            if (System.currentTimeMillis() >= deadline) {
                throw new TimeoutException("pollUntilTerminal timed out after " + maxWait + "ms");
            }
            long remaining = deadline - System.currentTimeMillis();
            Thread.sleep(Math.min(sleepMs, Math.max(remaining, 1L)));
        }
    }

    /**
     * 轮询任务直至终态（默认 interval=2s）。
     *
     * @param taskId  任务 ID
     * @param maxWait 最大等待时长（毫秒）
     * @param poll    单次轮询回调，返回任务状态字符串（SUCCESS / FAILED / PROCESSING 等）
     * @return 终态状态字符串
     * @throws TimeoutException 超时
     * @throws InterruptedException 线程被中断
     */
    public static String pollUntilTerminal(String taskId, long maxWait, PollingFunc<String> poll)
            throws TimeoutException, InterruptedException {
        return pollUntilTerminal(2000L, maxWait, poll, PollingUtil::isTerminal);
    }

    /**
     * 是否为终态状态。
     */
    public static boolean isTerminal(String status) {
        if (status == null) {
            return false;
        }
        String s = status.toUpperCase();
        return s.contains("SUCCESS") || s.contains("FAILED")
                || s.contains("CANCELLED") || s.contains("CANCELED");
    }

    /**
     * 单次轮询回调函数。
     */
    @FunctionalInterface
    public interface PollingFunc<T> {
        T poll();
    }

    /**
     * 轮询参数快照（便于日志与调试）。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PollConfig {
        /** 轮询间隔（毫秒，默认 2000） */
        @Builder.Default
        private long interval = 2000L;

        /** 最大等待时长（毫秒，默认 30min） */
        @Builder.Default
        private long maxWait = 30 * 60 * 1000L;
    }
}
