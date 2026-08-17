package com.infr.fs.service.config;

import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.Map;

/**
 * Kafka 配置（FS 详设 §4.4/§4.3/§4.5）
 * <p>
 * Topic 定义：
 * <ul>
 *   <li>fs.virus.scan —— 病毒扫描任务（§4.4）</li>
 *   <li>fs.audit.sign —— 审计签名补签队列（A-3）</li>
 *   <li>fs.recon.notify —— 对账回执通知（§4.5）</li>
 * </ul>
 */
@Configuration
public class KafkaConfig {

    /** 病毒扫描 topic */
    public static final String TOPIC_VIRUS_SCAN = "fs.virus.scan";
    /** 审计签名 topic */
    public static final String TOPIC_AUDIT_SIGN = "fs.audit.sign";
    /** 对账回执通知 topic */
    public static final String TOPIC_RECON_NOTIFY = "fs.recon.notify";

    @Bean
    public ProducerFactory<String, String> fsProducerFactory(KafkaProperties kafkaProperties) {
        Map<String, Object> props = kafkaProperties.buildProducerProperties();
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }
}
