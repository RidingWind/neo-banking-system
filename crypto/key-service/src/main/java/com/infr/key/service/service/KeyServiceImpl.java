package com.infr.key.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.hsm.HsmGateway;
import com.infr.key.service.entity.KeyMetadata;
import com.infr.key.service.entity.KeyVersion;
import com.infr.key.service.mapper.KeyMetadataMapper;
import com.infr.key.service.mapper.KeyVersionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 密钥管理服务核心实现（详设 §3）
 * <p>
 * 职责：KeyVersion 定位、密钥状态校验、DEK 包装密文分发、密钥全生命周期管理、依赖检测。
 * 不做密码运算；密钥本体（明文/私钥）不落数据库，仅存于 HSM。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KeyServiceImpl {

    private final KeyMetadataMapper keyMetadataMapper;
    private final KeyVersionMapper keyVersionMapper;
    private final HsmGateway hsmGateway;
    private final DekCacheService dekCacheService;
    private final DualApprovalService dualApprovalService;

    /**
     * 创建密钥（详设 §3.4.1）
     */
    @Transactional
    public String createKey(String domain, String algorithm, String purpose,
                            int validDays, String keyType, String kekId, String operator) {
        // ① purpose 强制单选（一密钥一用途校验）
        validatePurpose(purpose);

        // ② 算法-用途白名单校验（拒绝弱参数）
        validateAlgoPurpose(algorithm, purpose);

        // ③ HSM.generateKey()（DRBG 生成，私钥永不出 HSM）
        String hsmKeyHandle = hsmGateway.generateKey(algorithm, keyType);

        // 如果有 KEK，用 KEK 包装
        byte[] wrappedDek = null;
        if (kekId != null && !kekId.isBlank()) {
            // 获取 KEK 句柄（简化：实际应从 KEK 元数据获取）
            wrappedDek = hsmGateway.wrapKey(hsmKeyHandle, kekId);
        }

        // ④ 写入 key_metadata + key_version(v1, Active)
        String keyId = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();

        KeyMetadata metadata = KeyMetadata.builder()
                .keyId(keyId)
                .domain(domain)
                .algorithm(algorithm)
                .purpose(purpose)
                .status(KeyLifecycleStateMachine.KeyStatus.ACTIVE.value())
                .keyType(keyType)
                .kekId(kekId)
                .validDays(validDays)
                .createdAt(now)
                .updatedAt(now)
                .build();
        keyMetadataMapper.insert(metadata);

        KeyVersion version = KeyVersion.builder()
                .keyId(keyId)
                .keyVersion(1)
                .keyStatus(KeyLifecycleStateMachine.KeyStatus.ACTIVE.value())
                .activatedAt(now)
                .dependentCipherCount(0L)
                .build();
        keyVersionMapper.insert(version);

        log.info("密钥创建成功: keyId={}, domain={}, algorithm={}, purpose={}, operator={}",
                keyId, domain, algorithm, purpose, operator);

        return keyId;
    }

    /**
     * 轮换密钥（详设 §3.4.2）
     */
    @Transactional
    public void rotateKey(String keyId, String operator, String approver) {
        // ① 双人复核
        dualApprovalService.validateApproval(operator, approver, "rotate:" + keyId);

        KeyMetadata metadata = getKeyMetadata(keyId);

        // ② 获取当前 Active 版本
        KeyVersion currentActive = getActiveVersion(keyId);
        if (currentActive == null) {
            throw new CryptoException(ErrorCode.KEY_NOT_FOUND,
                    "no active version for key: " + keyId);
        }

        // ③ HSM 生成新 Version DEK，标记 Active
        String newHsmHandle = hsmGateway.generateKey(metadata.getAlgorithm(), metadata.getKeyType());
        int newVersion = currentActive.getKeyVersion() + 1;
        LocalDateTime now = LocalDateTime.now();

        KeyVersion newVersionEntity = KeyVersion.builder()
                .keyId(keyId)
                .keyVersion(newVersion)
                .keyStatus(KeyLifecycleStateMachine.KeyStatus.ACTIVE.value())
                .activatedAt(now)
                .dependentCipherCount(0L)
                .build();
        keyVersionMapper.insert(newVersionEntity);

        // ④ 旧 Version → Rotating（宽限期内可解密）
        KeyLifecycleStateMachine.validateTransition(
                KeyLifecycleStateMachine.KeyStatus.ACTIVE,
                KeyLifecycleStateMachine.KeyStatus.ROTATING);
        currentActive.setKeyStatus(KeyLifecycleStateMachine.KeyStatus.ROTATING.value());
        keyVersionMapper.updateById(currentActive);

        // ⑤ 发布新 Version 到 DEK 缓存；Kafka 广播失效
        dekCacheService.invalidate(keyId, currentActive.getKeyVersion());

        log.info("密钥轮换成功: keyId={}, oldV={}, newV={}, operator={}, approver={}",
                keyId, currentActive.getKeyVersion(), newVersion, operator, approver);
    }

    /**
     * 销毁密钥（详设 §3.4.3）
     */
    @Transactional
    public void destroyKey(String keyId, int keyVersion, String operator, String approver, String reason) {
        // ① 双人复核
        dualApprovalService.validateApproval(operator, approver, "destroy:" + keyId + ":" + keyVersion);

        KeyVersion version = getVersion(keyId, keyVersion);
        if (KeyLifecycleStateMachine.isDestroyed(
                KeyLifecycleStateMachine.KeyStatus.from(version.getKeyStatus()))) {
            throw new CryptoException(ErrorCode.KEY_DESTROYED,
                    "key already destroyed: " + keyId + " v" + keyVersion);
        }

        // ② 活跃数据依赖检测
        if (version.getDependentCipherCount() != null && version.getDependentCipherCount() > 0) {
            throw new CryptoException(ErrorCode.ACTIVE_DEPENDENCY,
                    "active dependency detected: " + version.getDependentCipherCount() + " ciphers");
        }

        // ③ HSM 物理销毁 + 数据库逻辑销毁
        if (version.getHsmKeyHandle() != null) {
            hsmGateway.destroyKey(version.getHsmKeyHandle());
        }

        KeyLifecycleStateMachine.validateTransition(
                KeyLifecycleStateMachine.KeyStatus.from(version.getKeyStatus()),
                KeyLifecycleStateMachine.KeyStatus.DESTROYED);
        version.setKeyStatus(KeyLifecycleStateMachine.KeyStatus.DESTROYED.value());
        keyVersionMapper.updateById(version);

        // ④ Kafka 广播失效
        dekCacheService.invalidate(keyId, keyVersion);

        log.info("密钥销毁成功: keyId={}, version={}, operator={}, approver={}, reason={}",
                keyId, keyVersion, operator, approver, reason);
    }

    /**
     * 获取当前 Active 密钥上下文（供 crypto-service 调用，详设 §3.2）
     */
    public KeyVersion getActiveVersion(String keyId) {
        KeyVersion version = keyVersionMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KeyVersion>()
                        .eq(KeyVersion::getKeyId, keyId)
                        .eq(KeyVersion::getKeyStatus, KeyLifecycleStateMachine.KeyStatus.ACTIVE.value())
                        .orderByDesc(KeyVersion::getKeyVersion)
                        .last("LIMIT 1"));
        return version;
    }

    public KeyMetadata getKeyMetadata(String keyId) {
        KeyMetadata metadata = keyMetadataMapper.selectById(keyId);
        if (metadata == null) {
            throw new CryptoException(ErrorCode.KEY_NOT_FOUND, "key not found: " + keyId);
        }
        return metadata;
    }

    public KeyVersion getVersion(String keyId, int keyVersion) {
        KeyVersion version = keyVersionMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KeyVersion>()
                        .eq(KeyVersion::getKeyId, keyId)
                        .eq(KeyVersion::getKeyVersion, keyVersion));
        if (version == null) {
            throw new CryptoException(ErrorCode.KEY_VERSION_INVALID,
                    "key version not found: " + keyId + " v" + keyVersion);
        }
        return version;
    }

    private void validatePurpose(String purpose) {
        if (purpose == null || purpose.isBlank()) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "purpose is required");
        }
        if (!purpose.equals("encryption") && !purpose.equals("signing") && !purpose.equals("authentication")) {
            throw new CryptoException(ErrorCode.PURPOSE_MISMATCH,
                    "invalid purpose: " + purpose + " (must be encryption/signing/authentication)");
        }
    }

    private void validateAlgoPurpose(String algorithm, String purpose) {
        // 算法-用途组合校验
        String algoUpper = algorithm.toUpperCase();
        boolean valid = switch (purpose.toLowerCase()) {
            case "encryption" -> algoUpper.equals("SM4") || algoUpper.equals("AES-256");
            case "signing" -> algoUpper.equals("SM2");
            case "authentication" -> algoUpper.equals("SM4") || algoUpper.equals("AES-256");
            default -> false;
        };
        if (!valid) {
            throw new CryptoException(ErrorCode.PURPOSE_MISMATCH,
                    "algorithm-purpose mismatch: " + algorithm + " for " + purpose);
        }
    }
}
