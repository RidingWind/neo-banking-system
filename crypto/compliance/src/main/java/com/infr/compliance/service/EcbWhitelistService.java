package com.infr.compliance.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * ECB 白名单审批服务（详设 §5.1）
 * <p>
 * ECB（Electronic Codebook）模式安全性弱，默认全局禁用，仅白名单内的 systemId
 * 经审批后才可使用（依赖 crypto_policy 中 ecb.whitelist 策略项）。
 * <p>
 * 安全约束：
 * <ul>
 *   <li>ECB 白名单变更需最高权限 + 双人审批（operator ⊕ approver 互斥）</li>
 *   <li>非白名单 systemId 调用 ECB 一律拒绝（ALGO_DISABLED）</li>
 * </ul>
 */
@Slf4j
@Service
public class EcbWhitelistService {

    /** ECB 白名单策略键 */
    static final String ECB_WHITELIST_KEY = "ecb.whitelist";

    /** ECB 禁用期限策略键 */
    static final String ECB_DEADLINE_KEY = "ecb.disable_deadline";

    private final PolicyService policyService;

    public EcbWhitelistService(PolicyService policyService) {
        this.policyService = policyService;
    }

    /**
     * 系统是否已进入 ECB 白名单
     *
     * @param systemId 系统标识
     * @return true=允许使用 ECB
     */
    public boolean isEcbWhitelisted(String systemId) {
        if (systemId == null || systemId.isBlank()) {
            return false;
        }
        Set<String> whitelist = readEcbWhitelist();
        return whitelist.contains(systemId.trim());
    }

    /**
     * 将系统加入 ECB 白名单（最高权限 + 双人审批）
     *
     * @param systemId 待授权的系统标识
     * @param operator 操作人（最高权限管理员A）
     * @param approver 审批人（最高权限管理员B），与 operator 互斥
     */
    public void addEcbWhitelist(String systemId, String operator, String approver) {
        // 最高权限 + 双人审批（互斥规则）
        validateHighestPrivilegeDualApproval(operator, approver, "add ECB whitelist " + systemId);

        if (systemId == null || systemId.isBlank()) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "systemId must not be blank");
        }
        String target = systemId.trim();

        Set<String> whitelist = readEcbWhitelist();
        if (!whitelist.add(target)) {
            log.info("ECB 白名单已存在，跳过: systemId={}", target);
            return;
        }
        String newValue = String.join(",", whitelist);
        // 复用策略服务落库（其内部仍做双人审批，双重保险）
        policyService.setPolicy(ECB_WHITELIST_KEY, newValue, operator, approver);

        log.info("ECB 白名单新增(最高权限+双人审批): systemId={}, operator={}, approver={}",
                target, operator, approver);
    }

    /**
     * 读取当前 ECB 白名单（comma 分隔 → Set）
     */
    private Set<String> readEcbWhitelist() {
        String value = policyService.getPolicy(ECB_WHITELIST_KEY);
        if (value == null || value.isBlank()) {
            return new LinkedHashSet<>();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * 最高权限 + 双人审批校验
     * <p>
     * ECB 白名单属于高风险策略变更，除互斥规则外，还要求操作人与审批人
     * 均具备最高权限（生产实现接入四权/鉴权服务校验角色）。
     */
    private void validateHighestPrivilegeDualApproval(String operator, String approver, String action) {
        if (operator == null || approver == null) {
            throw new CryptoException(ErrorCode.AUTH_FAILED,
                    "operator and approver are required for " + action);
        }
        if (operator.equals(approver)) {
            throw new CryptoException(ErrorCode.PERMISSION_DENIED,
                    "operator and approver must be different (互斥规则): " + action);
        }
        // TODO: 生产环境接入四权/鉴权服务，校验 operator/approver 具备最高权限角色
    }
}
