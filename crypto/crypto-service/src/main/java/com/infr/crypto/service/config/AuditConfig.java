package com.infr.crypto.service.config;

import com.infr.crypto.common.audit.AuditSink;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 审计配置
 * <p>
 * 默认提供日志审计 Sink，生产环境应替换为 WORM 审计存储实现。
 */
@Configuration
public class AuditConfig {

    @Bean
    @ConditionalOnMissingBean
    public AuditSink auditSink() {
        return new LoggingAuditSink();
    }

    /**
     * 日志审计 Sink（开发/测试用）
     * 生产应替换为 WORM 审计存储（MinIO Object Lock + 哈希链 + SM2 签名）
     */
    static class LoggingAuditSink implements AuditSink {
        private static final Logger log = LoggerFactory.getLogger(LoggingAuditSink.class);

        @Override
        public void write(AuditEvent event) {
            log.info("AUDIT: op={}, keyId={}, v={}, caller={}, algo={}, mode={}, result={}, cost={}ms, traceId={}",
                    event.opType(), event.keyId(), event.keyVersion(), event.caller(),
                    event.algorithm(), event.mode(), event.result(), event.costMs(), event.traceId());
        }
    }
}
