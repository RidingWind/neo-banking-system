package com.infr.cert.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * 证书生命周期状态机（详设 §4.1）
 * <p>
 * 状态流转：
 * <pre>
 * Create(Active) → Renewing → Revoked / Expired / Archived
 * </pre>
 * <ul>
 *   <li>Active：可签发/可用（可参与 TLS/TLCP 握手、签名验签）</li>
 *   <li>Renewing：轮换中，旧证书处于宽限期，可继续用于验证/解密，禁止新签发</li>
 *   <li>Revoked：吊销（CRL/OCSP 生效），拒绝一切操作</li>
 *   <li>Expired：过期，拒绝签发，仅可用于历史验证（审计）</li>
 *   <li>Archived：归档，仅保留审计追溯，拒绝在线使用</li>
 * </ul>
 */
public final class CertStateMachine {

    /**
     * 证书状态
     */
    public enum CertStatus {
        ACTIVE("Active"),
        RENEWING("Renewing"),
        REVOKED("Revoked"),
        EXPIRED("Expired"),
        ARCHIVED("Archived");

        private final String value;

        CertStatus(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }

        public static CertStatus from(String value) {
            for (CertStatus s : values()) {
                if (s.value.equalsIgnoreCase(value)) {
                    return s;
                }
            }
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "unknown cert status: " + value);
        }
    }

    /**
     * 允许的状态转换
     */
    private static final Map<CertStatus, Set<CertStatus>> TRANSITIONS = new EnumMap<>(CertStatus.class);

    static {
        TRANSITIONS.put(CertStatus.ACTIVE, Set.of(CertStatus.RENEWING, CertStatus.REVOKED, CertStatus.ARCHIVED));
        TRANSITIONS.put(CertStatus.RENEWING, Set.of(CertStatus.REVOKED, CertStatus.EXPIRED, CertStatus.ARCHIVED));
        TRANSITIONS.put(CertStatus.REVOKED, Set.of(CertStatus.ARCHIVED));
        TRANSITIONS.put(CertStatus.EXPIRED, Set.of(CertStatus.ARCHIVED));
        TRANSITIONS.put(CertStatus.ARCHIVED, Set.of()); // 归档后不可恢复
    }

    /**
     * 校验状态转换是否合法，非法则抛出异常
     */
    public static void validateTransition(CertStatus from, CertStatus to) {
        Set<CertStatus> allowed = TRANSITIONS.get(from);
        if (allowed == null || !allowed.contains(to)) {
            throw new CryptoException(ErrorCode.KEY_VERSION_INVALID,
                    "illegal cert status transition: " + from.value() + " → " + to.value());
        }
    }

    /**
     * 判断是否允许签发（仅 Active 可参与新握手/签名签发）
     */
    public static boolean canIssue(CertStatus status) {
        return status == CertStatus.ACTIVE;
    }

    /**
     * 判断是否允许吊销（Active / Renewing 可吊销；已吊销/过期/归档不可重复吊销）
     */
    public static boolean canRevoke(CertStatus status) {
        return status == CertStatus.ACTIVE || status == CertStatus.RENEWING;
    }

    /**
     * 判断证书是否已过期
     */
    public static boolean isExpired(CertStatus status) {
        return status == CertStatus.EXPIRED;
    }
}
