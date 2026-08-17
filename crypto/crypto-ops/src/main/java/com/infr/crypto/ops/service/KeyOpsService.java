package com.infr.crypto.ops.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.ops.dto.CreateKeyRequest;
import com.infr.crypto.ops.dto.KeyDetail;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 密钥管理操作服务（详设 §9.1 密钥管理接口）。
 * <p>
 * 当前为内存占位实现，后续替换为调用 key-service gRPC。
 */
@Slf4j
@Service
public class KeyOpsService {

    private final Map<String, KeyDetail> keyStore = new ConcurrentHashMap<>();
    private final AtomicInteger idSeq = new AtomicInteger(0);

    /**
     * 创建密钥。
     *
     * @param request 创建请求
     * @return 密钥详情
     */
    public KeyDetail createKey(CreateKeyRequest request) {
        String keyId = "key-" + idSeq.incrementAndGet();
        KeyDetail detail = KeyDetail.builder()
                .keyId(keyId)
                .keyName(request.getKeyName())
                .purpose(request.getPurpose())
                .algorithm(request.getAlgorithm())
                .currentVersion(request.getVersion())
                .status("ACTIVE")
                .createdAt(Instant.now())
                .lastRotatedAt(null)
                .build();
        keyStore.put(keyId, detail);
        log.info("创建密钥: keyId={}, name={}", keyId, request.getKeyName());
        return detail;
    }

    /**
     * 列出所有密钥。
     *
     * @return 密钥列表
     */
    public List<KeyDetail> listKeys() {
        return List.copyOf(keyStore.values());
    }

    /**
     * 查询密钥详情。
     *
     * @param keyId 密钥 ID
     * @return 密钥详情
     */
    public KeyDetail getKey(String keyId) {
        KeyDetail detail = keyStore.get(keyId);
        if (detail == null) {
            throw new CryptoException(ErrorCode.KEY_NOT_FOUND, "keyId=" + keyId);
        }
        return detail;
    }

    /**
     * 轮换密钥（版本递增）。
     *
     * @param keyId 密钥 ID
     * @return 更新后的密钥详情
     */
    public KeyDetail rotateKey(String keyId) {
        KeyDetail detail = getKey(keyId);
        if ("DESTROYED".equals(detail.getStatus())) {
            throw new CryptoException(ErrorCode.KEY_DESTROYED, "keyId=" + keyId);
        }
        KeyDetail rotated = detail.toBuilder()
                .currentVersion(detail.getCurrentVersion() + 1)
                .lastRotatedAt(Instant.now())
                .build();
        keyStore.put(keyId, rotated);
        log.info("密钥轮换: keyId={}, newVersion={}", keyId, rotated.getCurrentVersion());
        return rotated;
    }

    /**
     * 销毁密钥。
     *
     * @param keyId 密钥 ID
     */
    public void destroyKey(String keyId) {
        KeyDetail detail = getKey(keyId);
        if ("DESTROYED".equals(detail.getStatus())) {
            throw new CryptoException(ErrorCode.KEY_DESTROYED, "keyId=" + keyId);
        }
        KeyDetail destroyed = detail.toBuilder()
                .status("DESTROYED")
                .build();
        keyStore.put(keyId, destroyed);
        log.info("密钥销毁: keyId={}", keyId);
    }
}
