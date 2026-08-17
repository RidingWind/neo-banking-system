package com.infr.crypto.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 策略校验器（详设 §2.3 ③, §5.1）
 * <p>
 * 算法-用途白名单校验（拒绝弱参数、弱随机数）。
 * 白名单配置由 compliance 服务经 Nacos 下发。
 */
@Service
public class PolicyValidator {

    // 算法白名单（详设 §5.1 algo.whitelist）
    private static final Set<String> ALGO_WHITELIST = Set.of(
            "SM2", "SM3", "SM4", "AES-256", "SHA-256"
    );

    // 对称模式白名单（详设 §5.1 mode.whitelist，无 ECB）
    private static final Set<String> MODE_WHITELIST = Set.of(
            "GCM", "CBC"
    );

    // 密钥用途白名单（详设 §5.1 purpose.whitelist）
    private static final Set<String> PURPOSE_WHITELIST = Set.of(
            "encryption", "signing", "authentication"
    );

    // ECB 白名单（默认空，变更需最高权限+双人审批）
    private static final Set<String> ECB_WHITELIST = Set.of();

    /**
     * 校验算法-用途组合
     */
    public void validateAlgoPurpose(String algorithm, String mode, String purpose) {
        // 算法白名单
        if (!ALGO_WHITELIST.contains(algorithm.toUpperCase())) {
            throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "algorithm not in whitelist: " + algorithm);
        }
        // 模式白名单（对称算法才校验模式）
        if (mode != null && !mode.isBlank()) {
            String modeUpper = mode.toUpperCase();
            if ("ECB".equals(modeUpper)) {
                // ECB 特殊处理（AC-15）
                if (!ECB_WHITELIST.contains(algorithm)) {
                    throw new CryptoException(ErrorCode.ALGO_DISABLED,
                            "ECB mode rejected for algorithm: " + algorithm + " (AC-15)");
                }
                // 白名单内的 ECB 需双人审批（由 EcbApprovalFlow 处理）
            } else if (!MODE_WHITELIST.contains(modeUpper)) {
                throw new CryptoException(ErrorCode.MODE_NOT_ALLOWED,
                        "mode not in whitelist: " + mode);
            }
        }
        // 用途白名单
        if (purpose != null && !purpose.isBlank()) {
            if (!PURPOSE_WHITELIST.contains(purpose.toLowerCase())) {
                throw new CryptoException(ErrorCode.PURPOSE_MISMATCH,
                        "purpose not in whitelist: " + purpose);
            }
        }
    }

    /**
     * 校验一密钥一用途（AC-16）
     */
    public void validateOneKeyOnePurpose(String keyId, String requestedPurpose, String keyPurpose) {
        if (keyPurpose == null) {
            throw new CryptoException(ErrorCode.PURPOSE_MISMATCH,
                    "key " + keyId + " has no purpose defined");
        }
        if (!keyPurpose.equalsIgnoreCase(requestedPurpose)) {
            throw new CryptoException(ErrorCode.PURPOSE_MISMATCH,
                    "key " + keyId + " purpose=" + keyPurpose + " but requested=" + requestedPurpose);
        }
    }
}
