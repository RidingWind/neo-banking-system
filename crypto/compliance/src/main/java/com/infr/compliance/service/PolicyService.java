package com.infr.compliance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.infr.compliance.entity.CryptoPolicy;
import com.infr.compliance.mapper.CryptoPolicyMapper;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 策略配置服务（详设 §5.1）
 * <p>
 * 负责策略配置项的读写，策略键包括：
 * <ul>
 *   <li>algo.whitelist / purpose.whitelist / mode.whitelist / ecb.whitelist</li>
 *   <li>ecb.disable_deadline / rotate.period</li>
 *   <li>audit.worm.enabled / alert.threshold.*</li>
 * </ul>
 * <p>
 * 策略变更走双人审批（§5.1）：发起人 ⊕ 审批人互斥，记录操作人与审批人。
 * 变更同时通过 Nacos 下发到各运行态服务（生产实现中 push 到配置中心）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PolicyService {

    private final CryptoPolicyMapper policyMapper;

    /**
     * 查询策略值
     *
     * @param key 策略键，如 algo.whitelist
     * @return 策略值；不存在返回 null
     */
    public String getPolicy(String key) {
        CryptoPolicy policy = policyMapper.selectById(key);
        return policy != null ? policy.getPolicyValue() : null;
    }

    /**
     * 设置策略值（双人审批）
     *
     * @param key      策略键
     * @param value    新策略值
     * @param operator 操作人（管理员A）
     * @param approver 审批人（管理员B），与 operator 互斥
     */
    @Transactional
    public void setPolicy(String key, String value, String operator, String approver) {
        validateDualApproval(operator, approver, "set policy " + key);
        if (key == null || key.isBlank() || value == null) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "policy key and value must not be blank");
        }

        LocalDateTime now = LocalDateTime.now();
        CryptoPolicy existing = policyMapper.selectById(key);
        CryptoPolicy policy;
        if (existing != null) {
            existing.setPolicyValue(value);
            existing.setUpdatedBy(operator);
            existing.setApprovalBy(approver);
            existing.setUpdatedAt(now);
            policy = existing;
        } else {
            policy = CryptoPolicy.builder()
                    .policyKey(key)
                    .policyValue(value)
                    .scope("global")
                    .updatedBy(operator)
                    .approvalBy(approver)
                    .updatedAt(now)
                    .build();
        }
        if (existing != null) {
            policyMapper.updateById(policy);
        } else {
            policyMapper.insert(policy);
        }

        // 变更后下发到运行态服务（生产实现通过 Nacos 推送）
        publishToNacos(key, value);

        log.info("策略变更(双人审批): key={}, value={}, operator={}, approver={}",
                key, value, operator, approver);
    }

    /**
     * 列出全部策略配置
     *
     * @return 策略键 → 策略值
     */
    public Map<String, String> listPolicies() {
        List<CryptoPolicy> policies = policyMapper.selectList(
                new LambdaQueryWrapper<CryptoPolicy>().orderByAsc(CryptoPolicy::getPolicyKey));
        return policies.stream()
                .collect(Collectors.toMap(CryptoPolicy::getPolicyKey, CryptoPolicy::getPolicyValue,
                        (a, b) -> b));
    }

    /**
     * 获取全部策略实体（含审批信息）
     */
    public List<CryptoPolicy> listPolicyEntities() {
        return policyMapper.selectList(
                new LambdaQueryWrapper<CryptoPolicy>().orderByAsc(CryptoPolicy::getPolicyKey));
    }

    /**
     * 双人审批校验：操作人与审批人互斥（§5.1）
     */
    private void validateDualApproval(String operator, String approver, String action) {
        if (operator == null || approver == null) {
            throw new CryptoException(ErrorCode.AUTH_FAILED,
                    "operator and approver are required for " + action);
        }
        if (operator.equals(approver)) {
            throw new CryptoException(ErrorCode.PERMISSION_DENIED,
                    "operator and approver must be different (互斥规则): " + action);
        }
    }

    /**
     * Nacos 下发占位：生产实现中通过配置中心 SDK 推送策略变更
     */
    private void publishToNacos(String key, String value) {
        // TODO: 接入 Nacos 配置下发，如 dataId=crypto-policy, group=compliance
        log.debug("策略下发 Nacos: {} = {}", key, value);
    }
}
