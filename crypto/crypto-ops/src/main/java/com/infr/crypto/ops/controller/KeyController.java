package com.infr.crypto.ops.controller;

import com.infr.crypto.ops.common.ApiResult;
import com.infr.crypto.ops.dto.CreateKeyRequest;
import com.infr.crypto.ops.dto.KeyDetail;
import com.infr.crypto.ops.service.KeyOpsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 密钥管理控制器（详设 §9.1 密钥管理接口）。
 * <p>
 * 提供密钥的创建、查询、轮换、销毁等运维操作。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/keys")
@RequiredArgsConstructor
public class KeyController {

    private final KeyOpsService keyOpsService;

    /**
     * 创建密钥（详设 §9.1 POST /api/v1/keys）。
     * <p>
     * 指定密钥名称、用途、算法，由 key-service 生成并返回密钥详情。
     *
     * @param request 创建请求
     * @return 统一响应，data 为 {@link KeyDetail}
     */
    @PostMapping
    public ApiResult<KeyDetail> createKey(@RequestBody CreateKeyRequest request) {
        log.info("创建密钥请求: {}", request.getKeyName());
        KeyDetail detail = keyOpsService.createKey(request);
        return ApiResult.ok(detail);
    }

    /**
     * 列出所有密钥（详设 §9.1 GET /api/v1/keys）。
     *
     * @return 统一响应，data 为密钥列表
     */
    @GetMapping
    public ApiResult<List<KeyDetail>> listKeys() {
        List<KeyDetail> keys = keyOpsService.listKeys();
        return ApiResult.ok(keys);
    }

    /**
     * 查询密钥详情（详设 §9.1 GET /api/v1/keys/{keyId}）。
     *
     * @param keyId 密钥逻辑 ID
     * @return 统一响应，data 为 {@link KeyDetail}
     */
    @GetMapping("/{keyId}")
    public ApiResult<KeyDetail> getKey(@PathVariable String keyId) {
        KeyDetail detail = keyOpsService.getKey(keyId);
        return ApiResult.ok(detail);
    }

    /**
     * 轮换密钥（详设 §9.1 POST /api/v1/keys/{keyId}/rotate）。
     * <p>
     * 生成新版本密钥，旧版本保留但标记为非当前。
     *
     * @param keyId 密钥逻辑 ID
     * @return 统一响应，data 为更新后的 {@link KeyDetail}
     */
    @PostMapping("/{keyId}/rotate")
    public ApiResult<KeyDetail> rotateKey(@PathVariable String keyId) {
        log.info("密钥轮换: keyId={}", keyId);
        KeyDetail detail = keyOpsService.rotateKey(keyId);
        return ApiResult.ok(detail);
    }

    /**
     * 销毁密钥（详设 §9.1 POST /api/v1/keys/{keyId}/destroy）。
     * <p>
     * 需先通过封存审批流程（§6 封存机制），存在活跃依赖时拒绝销毁。
     *
     * @param keyId 密钥逻辑 ID
     * @return 统一响应
     */
    @PostMapping("/{keyId}/destroy")
    public ApiResult<Void> destroyKey(@PathVariable String keyId) {
        log.info("密钥销毁: keyId={}", keyId);
        keyOpsService.destroyKey(keyId);
        return ApiResult.ok();
    }
}
