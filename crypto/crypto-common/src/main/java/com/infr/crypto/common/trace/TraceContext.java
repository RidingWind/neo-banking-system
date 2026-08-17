package com.infr.crypto.common.trace;

import org.slf4j.MDC;

/**
 * 追踪上下文工具（详设 §9.3）
 * <p>
 * X-Trace-Id 全链路追踪（OpenTelemetry + Jaeger）。
 * MDC 用于日志关联 traceId。
 */
public final class TraceContext {

    public static final String TRACE_ID_KEY = "traceId";
    public static final String SPAN_ID_KEY = "spanId";

    private TraceContext() {
    }

    /**
     * 设置当前线程的 traceId
     */
    public static void setTraceId(String traceId) {
        if (traceId != null) {
            MDC.put(TRACE_ID_KEY, traceId);
        }
    }

    /**
     * 获取当前线程的 traceId
     */
    public static String getTraceId() {
        return MDC.get(TRACE_ID_KEY);
    }

    /**
     * 生成新的 traceId
     */
    public static String generateTraceId() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 清除当前线程的追踪上下文
     */
    public static void clear() {
        MDC.remove(TRACE_ID_KEY);
        MDC.remove(SPAN_ID_KEY);
    }

    /**
     * 在指定 traceId 下执行
     */
    public static <T> T withTraceId(String traceId, java.util.function.Supplier<T> action) {
        String old = getTraceId();
        setTraceId(traceId);
        try {
            return action.get();
        } finally {
            if (old != null) {
                setTraceId(old);
            } else {
                clear();
            }
        }
    }
}
