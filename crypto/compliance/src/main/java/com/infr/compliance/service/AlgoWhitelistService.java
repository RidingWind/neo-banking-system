package com.infr.compliance.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 算法 / 模式 / 用途白名单服务（详设 §5.1）
 * <p>
 * 白名单从策略配置读取（policyKey: algo.whitelist / mode.whitelist / purpose.whitelist），
 * 未配置时使用内置默认白名单：
 * <ul>
 *   <li>算法：SM2, SM3, SM4, AES-256, SHA-256</li>
 *   <li>模式：GCM, CBC</li>
 *   <li>用途：encryption, signing, authentication</li>
 * </ul>
 * 命中白名单之外的一律拒绝（ALGO_DISABLED / MODE_NOT_ALLOWED）。
 */
@Slf4j
@Service
public class AlgoWhitelistService {

    /** 默认算法白名单 */
    static final Set<String> DEFAULT_ALGO_WHITELIST = Set.of(
            "SM2", "SM3", "SM4", "AES-256", "SHA-256");

    /** 默认加密模式白名单 */
    static final Set<String> DEFAULT_MODE_WHITELIST = Set.of("GCM", "CBC");

    /** 默认密钥用途白名单 */
    static final Set<String> DEFAULT_PURPOSE_WHITELIST = Set.of(
            "encryption", "signing", "authentication");

    private final PolicyService policyService;

    public AlgoWhitelistService(PolicyService policyService) {
        this.policyService = policyService;
    }

    /**
     * 算法是否被白名单允许
     *
     * @param algorithm 算法名，如 SM4 / AES-256
     * @throws CryptoException 不在白名单内抛 ALGO_DISABLED
     */
    public boolean isAlgoAllowed(String algorithm) {
        return isAllowed("algo.whitelist", algorithm, DEFAULT_ALGO_WHITELIST);
    }

    /**
     * 加密模式是否被白名单允许
     *
     * @param mode 模式，如 GCM / CBC
     * @throws CryptoException 不在白名单内抛 MODE_NOT_ALLOWED
     */
    public boolean isModeAllowed(String mode) {
        return isAllowed("mode.whitelist", mode, DEFAULT_MODE_WHITELIST);
    }

    /**
     * 密钥用途是否被白名单允许
     *
     * @param purpose 用途，如 encryption / signing
     * @throws CryptoException 不在白名单内抛 PURPOSE_MISMATCH
     */
    public boolean isPurposeAllowed(String purpose) {
        return isAllowed("purpose.whitelist", purpose, DEFAULT_PURPOSE_WHITELIST);
    }

    /**
     * 读取策略配置中的白名单（按逗号分隔），未配置则回落默认值
     * <p>
     * 统一将白名单项规范化为大写，确保与候选值（同样转大写）比较一致。
     */
    private Set<String> resolveWhitelist(String policyKey, Set<String> defaults) {
        String configured = policyService.getPolicy(policyKey);
        if (configured == null || configured.isBlank()) {
            return normalize(defaults);
        }
        return normalize(Arrays.stream(configured.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(java.util.stream.Collectors.toList()));
    }

    private Set<String> normalize(java.util.Collection<String> items) {
        return items.stream()
                .map(s -> s.toUpperCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
    }

    private boolean isAllowed(String policyKey, String candidate, Set<String> defaults) {
        if (candidate == null || candidate.isBlank()) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "whitelist candidate must not be blank");
        }
        Set<String> whitelist = resolveWhitelist(policyKey, defaults);
        return whitelist.contains(candidate.toUpperCase(Locale.ROOT));
    }
}
