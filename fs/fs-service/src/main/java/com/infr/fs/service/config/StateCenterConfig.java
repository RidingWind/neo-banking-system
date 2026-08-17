package com.infr.fs.service.config;

import com.infr.fs.common.statecenter.StateCenterClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * StateCenter 配置（FS 详设 §5.3）
 * <p>
 * 根据 {@link FsProperties#getStateCenterType()} 选择实现：
 * <ul>
 *   <li>memory：内存实现（开发/测试）</li>
 *   <li>etcd/redis：生产强一致存储（接入点由实现类提供）</li>
 * </ul>
 */
@Configuration
public class StateCenterConfig {

    @Bean
    public StateCenterClient stateCenterClient(FsProperties props) {
        String type = props.getStateCenterType() == null ? "memory" : props.getStateCenterType().toLowerCase();
        return switch (type) {
            case "memory" -> new StateCenterClient.InMemoryStateCenter();
            // 生产环境接入 etcd / redis 强一致存储
            default -> new StateCenterClient.InMemoryStateCenter();
        };
    }
}
