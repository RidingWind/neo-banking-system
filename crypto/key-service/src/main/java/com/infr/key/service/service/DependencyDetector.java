package com.infr.key.service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 活跃依赖检测（详设 §3.4.3）
 * <p>
 * 销毁密钥前执行：
 * <ol>
 *   <li>密文引用登记查询</li>
 *   <li>存量密文版本扫描</li>
 *   <li>生成依赖清单</li>
 * </ol>
 * 存在活跃依赖 → 阻断返回依赖清单；无依赖/已确认迁移 → 允许销毁。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DependencyDetector {

    /**
     * 检测指定密钥版本的活跃依赖
     *
     * @param keyId      密钥 ID
     * @param keyVersion 密钥版本
     * @return 依赖清单（空表示无依赖）
     */
    public java.util.List<String> detectDependencies(String keyId, int keyVersion) {
        // 实际应查询密文引用登记表 + 扫描存量密文
        // 此处返回空列表表示无依赖（简化实现）
        log.info("依赖检测: keyId={}, version={}", keyId, keyVersion);
        return java.util.List.of();
    }

    /**
     * 增加密文引用计数（加密时调用）
     */
    public void incrementDependency(String keyId, int keyVersion) {
        log.debug("增加密文引用: keyId={}, version={}", keyId, keyVersion);
        // 实际应 UPDATE key_version SET dependent_cipher_count = dependent_cipher_count + 1
    }

    /**
     * 减少密文引用计数（密文删除/迁移时调用）
     */
    public void decrementDependency(String keyId, int keyVersion) {
        log.debug("减少密文引用: keyId={}, version={}", keyId, keyVersion);
        // 实际应 UPDATE key_version SET dependent_cipher_count = dependent_cipher_count - 1
    }
}
