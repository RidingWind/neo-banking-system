package com.infr.fs.service.config;

import com.infr.fs.service.audit.AuditService.WormSink;
import com.infr.fs.service.entity.AuditRecord;
import com.infr.fs.service.mapper.AuditRecordMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * WORM 存储配置（FS 详设 §5.2 独立 WORM）
 * <p>
 * 生产接入 MinIO 对象锁 / 独立审计库的 WORM 写。
 * 默认提供落库到审计表的实现（数据库作为兜底 WORM 载体）。
 */
@Configuration
public class WormSinkConfig {

    @Bean
    public WormSink wormSink(AuditRecordMapper auditRecordMapper) {
        // 生产替换为 MinIO 对象锁（Object Lock / 合规保留策略）或独立 WORM 存储写
        return rec -> auditRecordMapper.updateById(rec);
    }
}
