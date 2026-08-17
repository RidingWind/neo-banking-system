package com.infr.crypto.service.config;

import com.infr.crypto.common.hsm.HsmGateway;
import com.infr.crypto.common.hsm.NonceGenerator;
import com.infr.crypto.common.hsm.NonceReuseDetector;
import com.infr.crypto.common.hsm.SoftwareHsmGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * HSM 配置（详设 D-2）
 * <p>
 * 通过 crypto.hsm.provider 配置切换：
 * <ul>
 *   <li>software：使用 SoftwareHsmGateway（开发/测试）</li>
 *   <li>vendor：使用厂商实现（生产，需提供 HsmGateway Bean）</li>
 * </ul>
 */
@Configuration
public class HsmConfig {

    @Bean
    @ConditionalOnProperty(name = "crypto.hsm.provider", havingValue = "software", matchIfMissing = true)
    @ConditionalOnMissingBean(HsmGateway.class)
    public HsmGateway softwareHsmGateway() {
        return new SoftwareHsmGateway();
    }

    @Bean
    @ConditionalOnMissingBean
    public NonceReuseDetector nonceReuseDetector() {
        return new NonceReuseDetector();
    }

    @Bean
    @ConditionalOnMissingBean
    public NonceGenerator nonceGenerator(NonceReuseDetector detector) {
        return new NonceGenerator(new java.security.SecureRandom(), detector);
    }
}
