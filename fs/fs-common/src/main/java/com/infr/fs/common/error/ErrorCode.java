package com.infr.fs.common.error;

/**
 * FS 错误码总表（FS 详设 §八）
 */
public enum ErrorCode {

    OK("OK", 200, "成功"),
    DUPLICATE("DUPLICATE", 409, "幂等命中，返回 existingRecordId/status/result"),
    MISSING_IDEM_KEY("MISSING_IDEM_KEY", 400, "缺幂等键"),
    INVALID_CHUNK("INVALID_CHUNK", 400, "分片越界/指纹不符"),
    CHUNK_TIMEOUT("CHUNK_TIMEOUT", 408, "分片超时（30min/4h）"),
    RATE_LIMITED("RATE_LIMITED", 429, "限流（令牌桶/配额）"),
    SERVICE_UNAVAILABLE("SERVICE_UNAVAILABLE", 503, "熔断/背压"),
    KEY_NOT_FOUND("KEY_NOT_FOUND", 502, "密钥未就绪（from CRYPTO）"),
    HSM_BUSY("HSM_BUSY", 502, "HSM 过载"),
    INVALID_KEY_STATE("INVALID_KEY_STATE", 502, "密钥非 Active"),
    INVALID_DEK("INVALID_DEK", 502, "DEK 解密失败"),
    TASK_NOT_FOUND("TASK_NOT_FOUND", 404, "任务不存在"),
    TASK_NOT_CANCELLABLE("TASK_NOT_CANCELLABLE", 412, "任务不可取消（已终态）"),
    AUDIT_CHAIN_BROKEN("AUDIT_CHAIN_BROKEN", 500, "审计链校验失败"),
    SIGN_BACKLOG_WARN("SIGN_BACKLOG_WARN", 200, "签名队列积压告警"),
    INTERNAL_ERROR("INTERNAL_ERROR", 500, "内部错误"),
    INVALID_ARGUMENT("INVALID_ARGUMENT", 400, "参数校验失败"),
    PERMISSION_DENIED("PERMISSION_DENIED", 403, "越权（四权拦截）"),
    UNAUTHENTICATED("UNAUTHENTICATED", 401, "未认证");

    private final String code;
    private final int httpStatus;
    private final String message;

    ErrorCode(String code, int httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }

    public String code() {
        return code;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String message() {
        return message;
    }
}
