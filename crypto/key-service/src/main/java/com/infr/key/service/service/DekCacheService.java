package com.infr.key.service.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * DEK 缓存服务（详设 §2.4, D-4, H-3）
 * <p>
 * 安全约束：
 * <ul>
 *   <li>仅缓存 KEK 包装密文，明文仅进程内存</li>
 *   <li>TTL ≤ 5min（可配置）</li>
 *   <li>Kafka 失效广播清除</li>
 *   <li>内存清零</li>
 *   <li>禁 swap / 禁持久化（Redis 禁 AOF/RDB）</li>
 * </ul>
 */
@Slf4j
@Service
public class DekCacheService {

    /** 默认 TTL：5 分钟 */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;

    /** 本地内存缓存（明文 DEK 句柄，进程退出即清除） */
    private final Map<String, String> localCache = new ConcurrentHashMap<>();

    public DekCacheService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.ttl = DEFAULT_TTL;
    }

    /**
     * 缓存 KEK 包装密文
     *
     * @param keyId      密钥 ID
     * @param version    密钥版本
     * @param wrappedDek KEK 包装后的 DEK 密文
     */
    public void putWrappedDek(String keyId, int version, String wrappedDek) {
        String cacheKey = buildCacheKey(keyId, version);
        redisTemplate.opsForValue().set(cacheKey, wrappedDek, ttl);
        log.debug("DEK cached: key={}, ttl={}s", cacheKey, ttl.getSeconds());
    }

    /**
     * 获取 KEK 包装密文
     */
    public String getWrappedDek(String keyId, int version) {
        String cacheKey = buildCacheKey(keyId, version);
        return redisTemplate.opsForValue().get(cacheKey);
    }

    /**
     * 缓存本地 DEK 句柄（HSM 解包后）
     */
    public void putDekHandle(String keyId, int version, String handle) {
        localCache.put(buildCacheKey(keyId, version), handle);
    }

    /**
     * 获取本地 DEK 句柄
     */
    public String getDekHandle(String keyId, int version) {
        return localCache.get(buildCacheKey(keyId, version));
    }

    /**
     * 失效缓存（Kafka 广播触发，详设 §3.4.2）
     */
    public void invalidate(String keyId, int version) {
        String cacheKey = buildCacheKey(keyId, version);
        redisTemplate.delete(cacheKey);
        // 本地缓存清除 + 内存清零（句柄是字符串无法清零，但可移除引用）
        localCache.remove(cacheKey);
        log.info("DEK cache invalidated: key={}", cacheKey);
    }

    /**
     * 失效某 keyId 的所有版本缓存
     */
    public void invalidateAll(String keyId) {
        // 清除 Redis 中所有版本
        java.util.Set<String> keys = redisTemplate.keys("dek:" + keyId + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
        // 清除本地缓存
        localCache.keySet().removeIf(k -> k.startsWith("dek:" + keyId + ":"));
        log.info("All DEK cache invalidated for keyId={}", keyId);
    }

    private String buildCacheKey(String keyId, int version) {
        return "dek:" + keyId + ":" + version;
    }

    public Duration getTtl() {
        return ttl;
    }
}
