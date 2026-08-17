package com.infr.key.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * 密钥生命周期状态机（详设 §3.3）
 * <p>
 * 状态校验规则：
 * <ul>
 *   <li>Active：按用途白名单允许加解密/签名验签</li>
 *   <li>Rotating：仅旧版本可解密（配合新版本加密）</li>
 *   <li>Archived：仅可解密，禁止新加密或签名</li>
 *   <li>Destroyed：拒绝一切操作</li>
 * </ul>
 * 状态流转：
 * <pre>
 * Create(Active,v1) → Rotate → (新Version Active) 旧Version: Active→Rotating→Archived→Destroyed
 * </pre>
 */
public final class KeyLifecycleStateMachine {

    /**
     * 密钥状态
     */
    public enum KeyStatus {
        ACTIVE("Active"),
        ROTATING("Rotating"),
        ARCHIVED("Archived"),
        DESTROYED("Destroyed");

        private final String value;

        KeyStatus(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }

        public static KeyStatus from(String value) {
            for (KeyStatus s : values()) {
                if (s.value.equalsIgnoreCase(value)) {
                    return s;
                }
            }
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "unknown key status: " + value);
        }
    }

    /**
     * 允许的状态转换
     */
    private static final Map<KeyStatus, Set<KeyStatus>> TRANSITIONS = new EnumMap<>(KeyStatus.class);

    static {
        TRANSITIONS.put(KeyStatus.ACTIVE, Set.of(KeyStatus.ROTATING, KeyStatus.ARCHIVED, KeyStatus.DESTROYED));
        TRANSITIONS.put(KeyStatus.ROTATING, Set.of(KeyStatus.ARCHIVED, KeyStatus.DESTROYED));
        TRANSITIONS.put(KeyStatus.ARCHIVED, Set.of(KeyStatus.DESTROYED));
        TRANSITIONS.put(KeyStatus.DESTROYED, Set.of()); // 不可恢复
    }

    /**
     * 校验状态转换是否合法
     */
    public static void validateTransition(KeyStatus from, KeyStatus to) {
        Set<KeyStatus> allowed = TRANSITIONS.get(from);
        if (allowed == null || !allowed.contains(to)) {
            throw new CryptoException(ErrorCode.KEY_VERSION_INVALID,
                    "illegal key status transition: " + from.value() + " → " + to.value());
        }
    }

    /**
     * 判断指定状态下是否允许加密
     */
    public static boolean canEncrypt(KeyStatus status) {
        return status == KeyStatus.ACTIVE;
    }

    /**
     * 判断指定状态下是否允许解密
     */
    public static boolean canDecrypt(KeyStatus status) {
        return status == KeyStatus.ACTIVE
                || status == KeyStatus.ROTATING
                || status == KeyStatus.ARCHIVED;
    }

    /**
     * 判断指定状态下是否允许签名
     */
    public static boolean canSign(KeyStatus status) {
        return status == KeyStatus.ACTIVE;
    }

    /**
     * 判断指定状态下是否允许验签
     */
    public static boolean canVerify(KeyStatus status) {
        return status == KeyStatus.ACTIVE
                || status == KeyStatus.ROTATING
                || status == KeyStatus.ARCHIVED;
    }

    /**
     * 判断指定状态下是否拒绝一切操作
     */
    public static boolean isDestroyed(KeyStatus status) {
        return status == KeyStatus.DESTROYED;
    }
}
