package com.infr.audit.sign;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 审计签名服务启动类（详设 §6）
 */
@EnableScheduling
@SpringBootApplication
public class AuditSignApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuditSignApplication.class, args);
    }
}
