package com.infr.fs.service.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * FS 服务配置项（FS 详设 §7.2）
 * <p>
 * 覆盖限流、分片、审计批签名、对账、WORM 迁移、病毒扫描等全部核心参数。
 */
@Data
@Component
@ConfigurationProperties(prefix = "fs")
public class FsProperties {

    /** 分片大小默认值（单位：字节），默认 8MB */
    private long defaultChunkSize = 8L * 1024 * 1024;

    /** 单文件最大大小，默认 10GB */
    private long maxFileSize = 10L * 1024 * 1024 * 1024;

    /** 单机构并发上传任务上限 */
    private int maxConcurrentTasksPerOrg = 50;

    /** 单机构每秒令牌数（限流 §4.7） */
    private int rateLimitPerOrg = 1000;

    /** 幂等缓存 TTL（秒） */
    private long idempotentTtlSeconds = 86400;

    /** StateCenter 类型：memory / etcd / redis */
    private String stateCenterType = "memory";

    private Crypto crypto = new Crypto();
    private Audit audit = new Audit();
    private Chunk chunk = new Chunk();
    private Recon recon = new Recon();
    private Worm worm = new Worm();
    private Virus virus = new Virus();

    /** CRYPTO 平台调用配置（FS 详设 §3.2） */
    @Data
    public static class Crypto {
        private String baseUrl = "http://crypto-service:8080";
        private String auditSignKeyId = "audit_sign";
        private String fileSignKeyId = "sign";
        private String transitKeyId = "transit";
    }

    /** 审计配置（§4.3） */
    @Data
    public static class Audit {
        /** 每批审计记录条数（Merkle 批签名，每批仅 1 次 HSM 签名） */
        private int batchSize = 1000;
        /** 异步签名队列深度 */
        private int queueCapacity = 10000;
        /** 补签重试间隔（毫秒） */
        private long resignIntervalMs = 5000;
        /** 独立 WORM 存储开关 */
        private boolean wormEnabled = true;
    }

    /** 分片配置（§4.1） */
    @Data
    public static class Chunk {
        /** 任务级分片状态机超时（毫秒），默认 30min */
        private long taskTimeoutMs = 30L * 60 * 1000;
        /** 分片级上传超时（毫秒），默认 10min */
        private long chunkTimeoutMs = 10L * 60 * 1000;
        /** 并发分片数 */
        private int concurrentChunks = 8;
        /** 分片重试次数 */
        private int retryTimes = 3;
    }

    /** 对账配置（§4.5） */
    @Data
    public static class Recon {
        /** 对账窗口（毫秒），默认 24h */
        private long windowMs = 24L * 60 * 60 * 1000;
        /** 回执超时判定（毫秒），默认 2h */
        private long receiptTimeoutMs = 2L * 60 * 60 * 1000;
        /** 对账周期（毫秒），默认 5min */
        private long intervalMs = 5L * 60 * 1000;
    }

    /** WORM 迁移配置（§6.3） */
    @Data
    public static class Worm {
        /** 时间窗口开始（UTC，HH:mm） */
        private String windowStart = "00:00";
        /** 时间窗口结束（UTC，HH:mm） */
        private String windowEnd = "06:00";
        /** 单批迁移量上限 */
        private int maxBatch = 10000;
    }

    /** 病毒扫描配置（§4.4） */
    @Data
    public static class Virus {
        /** 扫描 worker 线程数 */
        private int workers = 4;
        /** 扫描超时（毫秒） */
        private long timeoutMs = 120000;
    }
}
