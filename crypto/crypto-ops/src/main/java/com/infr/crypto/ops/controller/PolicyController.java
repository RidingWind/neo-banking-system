package com.infr.crypto.ops.controller;

import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.ops.common.ApiResult;
import com.infr.crypto.ops.dto.PolicyDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 策略管理控制器（详设 §9.1 策略管理接口）。
 * <p>
 * 管理算法白名单、密钥轮换周期等全局策略，
 * 策略更新需双人审批（§4 四权分立）。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/policies")
@RequiredArgsConstructor
public class PolicyController {

    // 内存占位存储
    private final Map<String, PolicyDto> policyStore = new ConcurrentHashMap<>();

    /**
     * 列出所有策略（详设 §9.1 GET /api/v1/policies）。
     *
     * @return 统一响应，data 为策略列表
     */
    @GetMapping
    public ApiResult<List<PolicyDto>> listPolicies() {
        return ApiResult.ok(List.copyOf(policyStore.values()));
    }

    /**
     * 查询策略详情（详设 §9.1 GET /api/v1/policies/{key}）。
     *
     * @param key 策略键名
     * @return 统一响应，data 为 {@link PolicyDto}
     */
    @GetMapping("/{key}")
    public ApiResult<PolicyDto> getPolicy(@PathVariable String key) {
        PolicyDto policy = policyStore.get(key);
        if (policy == null) {
            return ApiResult.error(ErrorCode.KEY_NOT_FOUND, "policy key=" + key);
        }
        return ApiResult.ok(policy);
    }

    /**
     * 更新策略（详设 §9.1 PUT /api/v1/policies/{key}）。
     * <p>
     * 需双人审批：请求体中须包含 approverId，
     * 否则返回 APPROVAL_REQUIRED。
     *
     * @param key     策略键名
     * @param policy  策略内容（含审批人）
     * @return 统一响应，data 为更新后的 {@link PolicyDto}
     */
    @PutMapping("/{key}")
    public ApiResult<PolicyDto> updatePolicy(@PathVariable String key, @RequestBody PolicyDto policy) {
        if (policy.getApproverId() == null || policy.getApproverId().isBlank()) {
            return ApiResult.error(ErrorCode.APPROVAL_REQUIRED, "策略更新需双人审批，缺少 approverId");
        }
        policy.setKey(key);
        policyStore.put(key, policy);
        log.info("策略更新: key={}, approver={}", key, policy.getApproverId());
        return ApiResult.ok(policy);
    }
}
