package com.infr.compliance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 合规与策略服务启动类（详设 §五）
 * <p>
 * 职责（§5.1）：
 * <ul>
 *   <li>策略配置项下发（Nacos + crypto_policy 表）</li>
 *   <li>算法 / 用途 / 模式白名单</li>
 *   <li>ECB 白名单审批（最高权限 + 双人审批）</li>
 *   <li>审计防篡改三层组合（§5.2：哈希链 + 独立 WORM + 审计链 SM2 签名）</li>
 * </ul>
 */
@SpringBootApplication
public class ComplianceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ComplianceApplication.class, args);
    }
}
