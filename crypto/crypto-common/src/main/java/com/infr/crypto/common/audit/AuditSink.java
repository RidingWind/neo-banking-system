package com.infr.crypto.common.audit;

/**
 * 审计写入端接口
 * <p>
 * 审计日志主体存独立 WORM 平台（MinIO Object Lock），与业务数据库隔离。
 * DB 侧 audit_log_index 仅提供检索视图，禁止 DELETE/DROP。
 */
public interface AuditSink {

    /**
     * 写入审计日志
     *
     * @param event 审计事件
     */
    void write(AuditEvent event);

    /**
     * 审计事件
     */
    record AuditEvent(
            String opType,        // 操作类型：encrypt/decrypt/sign/verify/hash/hmac/rotate/destroy/seal...
            String keyId,         // 关联密钥 ID
            Integer keyVersion,   // 关联密钥版本
            String caller,        // 调用方
            String algorithm,     // 算法
            String mode,          // 模式
            String result,        // success / failure
            long costMs,          // 耗时（毫秒）
            String traceId        // 追踪 ID
    ) {
    }
}
