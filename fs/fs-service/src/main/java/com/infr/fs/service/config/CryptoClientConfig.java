package com.infr.fs.service.config;

import com.infr.fs.common.crypto.CryptoClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FS→CRYPTO 客户端配置（FS 详设 §3.2）
 */
@Configuration
public class CryptoClientConfig {

    @Bean
    public CryptoClient cryptoClient(FsProperties props) {
        FsProperties.Crypto crypto = props.getCrypto();
        return new CryptoClient(crypto.getBaseUrl(), crypto.getAuditSignKeyId());
    }
}
