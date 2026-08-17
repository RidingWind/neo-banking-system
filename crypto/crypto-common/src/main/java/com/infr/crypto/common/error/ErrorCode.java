package com.infr.crypto.common.error;

/**
 * 统一错误码（详设 §9.2）
 * <p>
 * 每个错误码映射到 HTTP/gRPC 状态码，并提供业务含义说明。
 * 所有模块共用此枚举，保证错误语义一致。
 */
public enum ErrorCode {

    // === 成功 ===
    OK("OK", 200, "成功"),

    // === 通用资源不存在 ===
    NOT_FOUND("NOT_FOUND", 404, "资源不存在"),

    // === 密钥相关 ===
    KEY_NOT_FOUND("KEY_NOT_FOUND", 404, "逻辑密钥不存在"),
    KEY_DESTROYED("KEY_DESTROYED", 412, "密钥已销毁/吊销，拒绝操作"),
    KEY_VERSION_INVALID("KEY_VERSION_INVALID", 400, "信封 Version 定位失败"),
    KEY_INACTIVE("KEY_INACTIVE", 412, "密钥非 Active 状态"),

    // === 算法/策略相关 ===
    ALGO_DISABLED("ALGO_DISABLED", 403, "算法/模式被白名单拒绝（含 ECB）"),
    PURPOSE_MISMATCH("PURPOSE_MISMATCH", 400, "密钥用途不符（一密钥一用途）"),
    MODE_NOT_ALLOWED("MODE_NOT_ALLOWED", 403, "加密模式不被允许"),

    // === 认证/权限相关 ===
    AUTH_FAILED("AUTH_FAILED", 401, "凭据校验失败"),
    PERMISSION_DENIED("PERMISSION_DENIED", 403, "越权（四权拦截）"),

    // === 密码运算相关 ===
    NONCE_REUSE("NONCE_REUSE", 412, "GCM Nonce 重用检测"),
    ENVELOPE_INVALID("ENVELOPE_INVALID", 400, "密文信封格式无效或被篡改"),
    DECRYPT_FAILED("DECRYPT_FAILED", 400, "解密失败（AAD 不匹配或密文损坏）"),
    SIGN_VERIFY_FAILED("SIGN_VERIFY_FAILED", 400, "签名验签失败"),

    // === 审计相关 ===
    AUDIT_CHAIN_BROKEN("AUDIT_CHAIN_BROKEN", 500, "审计链完整性校验失败"),
    AUDIT_SIGN_FAILED("AUDIT_SIGN_FAILED", 500, "审计签名失败"),
    AUDIT_SIGN_PENDING("AUDIT_SIGN_PENDING", 200, "审计签名降级：待补签"),

    // === 依赖检测相关 ===
    ACTIVE_DEPENDENCY("ACTIVE_DEPENDENCY", 412, "存在活跃依赖，阻断销毁/封存"),

    // === 幂等相关 ===
    DUPLICATE_IDEMPOTENCY("DUPLICATE_IDEMPOTENCY", 409, "幂等键重复"),
    MISSING_IDEM_KEY("MISSING_IDEM_KEY", 400, "缺少幂等键"),

    // === 审批相关 ===
    APPROVAL_REQUIRED("APPROVAL_REQUIRED", 412, "需要双人复核"),
    APPROVAL_REJECTED("APPROVAL_REJECTED", 412, "审批被驳回"),

    // === HSM 相关 ===
    HSM_BUSY("HSM_BUSY", 503, "HSM 过载"),
    HSM_UNAVAILABLE("HSM_UNAVAILABLE", 503, "HSM 不可用"),

    // === 内部错误 ===
    INTERNAL_ERROR("INTERNAL_ERROR", 500, "内部错误"),
    INVALID_ARGUMENT("INVALID_ARGUMENT", 400, "参数校验失败");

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

    /**
     * 映射到 gRPC 状态码（详设 §9.2）
     */
    public io.grpc.Status grpcStatus() {
        return switch (this) {
            case OK -> io.grpc.Status.OK;
            case NOT_FOUND, KEY_NOT_FOUND -> io.grpc.Status.NOT_FOUND;
            case KEY_DESTROYED, KEY_INACTIVE, ACTIVE_DEPENDENCY, APPROVAL_REQUIRED, APPROVAL_REJECTED, NONCE_REUSE ->
                    io.grpc.Status.FAILED_PRECONDITION;
            case KEY_VERSION_INVALID, PURPOSE_MISMATCH, INVALID_ARGUMENT, MISSING_IDEM_KEY, ENVELOPE_INVALID,
                 DECRYPT_FAILED, SIGN_VERIFY_FAILED -> io.grpc.Status.INVALID_ARGUMENT;
            case ALGO_DISABLED, MODE_NOT_ALLOWED, PERMISSION_DENIED -> io.grpc.Status.PERMISSION_DENIED;
            case AUTH_FAILED -> io.grpc.Status.UNAUTHENTICATED;
            case DUPLICATE_IDEMPOTENCY -> io.grpc.Status.ALREADY_EXISTS;
            case HSM_BUSY, HSM_UNAVAILABLE -> io.grpc.Status.UNAVAILABLE;
            case AUDIT_CHAIN_BROKEN, AUDIT_SIGN_FAILED, INTERNAL_ERROR -> io.grpc.Status.INTERNAL;
            default -> io.grpc.Status.UNKNOWN;
        };
    }
}
