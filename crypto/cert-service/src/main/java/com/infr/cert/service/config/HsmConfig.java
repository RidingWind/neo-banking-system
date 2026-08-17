package com.infr.cert.service.config;

import com.infr.crypto.common.hsm.HsmGateway;
import com.infr.crypto.common.hsm.SoftwareHsmGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * HSM 配置（详设 D-2）
 * <p>
 * 证书密钥对在 HSM 内生成，私钥永不出 HSM。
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
}
