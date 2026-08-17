package com.infr.fs.service;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * FS 统一文件传输平台服务端启动类（FS 详设 §1）
 * <p>
 * 单进程聚合多组件（APISIX 网关外部代理，此处内置 API Gateway 层）：
 * gateway / scheduler / transfer / audit / virus / recon / lifecycle / security
 */
@SpringBootApplication
@EnableScheduling
@MapperScan("com.infr.fs.service.mapper")
public class FsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FsServiceApplication.class, args);
    }
}
