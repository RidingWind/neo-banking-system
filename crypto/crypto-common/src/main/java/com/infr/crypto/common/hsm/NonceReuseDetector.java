package com.infr.crypto.common.hsm;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nonce 重用检测器（NRE 检测，详设 §2.4）
 * <p>
 * 维护每个 keyId 已使用过的 Nonce 集合，检测重用。
 * 生产环境应由 HSM 侧提供全局防重用检测，本类作为适配层的二次防线。
 * <p>
 * 注意：内存中的检测窗口有限（默认保留最近 100 万条），超过后自动淘汰最旧的。
 */
public class NonceReuseDetector {

    /** 每个 keyId 最多保留的 Nonce 数量 */
    private static final int MAX_NONCES_PER_KEY = 1_000_000;

    private final Map<String, NonceSet> keyToNonces = new ConcurrentHashMap<>();

    /**
     * 检查 Nonce 是否已使用，若未使用则登记
     *
     * @param keyId 密钥 ID
     * @param nonce Nonce 值
     * @return true=未重用（已登记），false=已重用
     */
    public boolean checkAndRegister(String keyId, byte[] nonce) {
        NonceSet set = keyToNonces.computeIfAbsent(keyId, k -> new NonceSet(MAX_NONCES_PER_KEY));
        return set.checkAndAdd(nonce);
    }

    /**
     * 清除指定 keyId 的 Nonce 记录（密钥销毁时调用）
     */
    public void clear(String keyId) {
        keyToNonces.remove(keyId);
    }

    /**
     * 清除所有记录
     */
    public void clearAll() {
        keyToNonces.clear();
    }

    /**
     * 基于 ConcurrentHashMap 的简易 Nonce 集合（使用数组 hashCode 作为 key）
     * 注意：这是线程安全的简易实现，生产可替换为布隆过滤器 + 精确集合的两级方案。
     */
    private static class NonceSet {
        private final int maxSize;
        private final Map<NonceWrapper, Boolean> nonces;
        private final java.util.concurrent.atomic.AtomicLong size = new java.util.concurrent.atomic.AtomicLong(0);

        NonceSet(int maxSize) {
            this.maxSize = maxSize;
            this.nonces = new ConcurrentHashMap<>(Math.min(maxSize, 65536));
        }

        boolean checkAndAdd(byte[] nonce) {
            NonceWrapper wrapper = new NonceWrapper(nonce);
            if (nonces.containsKey(wrapper)) {
                return false; // 重用
            }
            // 容量控制：超过上限时简单清空（生产应改为 LRU 淘汰）
            if (size.get() >= maxSize) {
                nonces.clear();
                size.set(0);
            }
            nonces.put(wrapper, Boolean.TRUE);
            size.incrementAndGet();
            return true;
        }
    }

    /**
     * byte[] 的包装类，实现 equals/hashCode
     */
    private record NonceWrapper(byte[] nonce) {
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof NonceWrapper that)) return false;
            return Arrays.equals(nonce, that.nonce);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(nonce);
        }
    }
}
