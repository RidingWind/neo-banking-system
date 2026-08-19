# neo-banking-system

> INFR 基础技术组件层：CRYPTO 加密与密钥管理平台 + FS 统一文件传输平台
>
> 模块编号：INFR-01（CRYPTO）、INFR-02（FS）

## 一、工程总览

本仓库为**单仓多模块**（Monorepo）组织，承载两个基础技术组件系统的完整实现：

| 子工程 | 模块编号 | 说明 | 详细设计文档 |
|--------|----------|------|-------------|
| `crypto/` | INFR-01 | 加密与密钥管理平台 | DD-INFR-01-CRYPTO-加密与密钥管理平台-v1.0.md |
| `fs/` | INFR-02 | 统一文件传输平台 | DD-INFR-02-FS-统一文件传输平台-详细设计-v1.0.md |

FS 平台依赖 CRYPTO 平台提供加密、签名与审计签名能力（见 FS 详设 §3.2 FS→CRYPTO 调用契约）。

## 二、模块结构

```
neo-banking-system/
├── pom.xml                         # 根聚合 pom
├── docs/                           # 架构与部署文档
├── crypto/                         # CRYPTO 加密与密钥管理平台
│   ├── crypto-api/                 # Protobuf / OpenAPI 契约
│   ├── crypto-common/              # 公共库（错误码/信封/HSM 适配/审计 SDK）
│   ├── crypto-sdk/                 # 多语言 SDK（Java）
│   ├── crypto-service/             # 加密服务
│   ├── key-service/                # 密钥管理服务
│   ├── cert-service/               # 证书管理服务
│   ├── compliance/                 # 合规与策略服务
│   ├── audit-sign-service/         # 审计签名服务（子设计 A）
│   ├── four-power-control/         # 四权分离服务（子设计 B）
│   ├── crypto-ops/                 # 运维控制台
│   └── deploy/                     # 部署配置（Docker/K8s/ArgoCD/Nacos）
└── fs/                             # FS 统一文件传输平台
    ├── fs-api/                     # REST API 契约 + DTO
    ├── fs-common/                  # 公共库（错误码/幂等/Merkle/哈希链）
    ├── fs-sdk/                     # 客户端 SDK
    ├── fs-service/                 # 核心服务（Gateway/Scheduler/Transfer/Audit/Virus/Recon/Lifecycle）
    └── deploy/                     # 部署配置
```

## 三、技术栈

| 领域 | 选型 |
|------|------|
| 语言/框架 | Java 17 + Spring Boot 3.2.x + Spring Cloud 2023.x |
| RPC | gRPC + Protobuf v3 |
| 网关 | APISIX（TLS 1.3 / TLCP 双证书） |
| 注册/配置 | Nacos |
| 消息 | Kafka |
| 缓存 | Redis Cluster（仅 KEK 包装密文） |
| 数据库 | GoldenDB（MySQL 兼容方言） |
| 审计存储 | MinIO + WORM（Object Lock） |
| 密钥存储 | HSM（国密认证 + FIPS 140-2 L3） |
| 国密算法 | BouncyCastle（SM2/SM3/SM4） |
| 可观测 | Prometheus + Grafana + ELK + Jaeger（OpenTelemetry） |

## 四、核心设计要点

### CRYPTO 平台
- **分层密钥体系**：RK → KEK → DEK/签名密钥（M-1）
- **一密钥一用途**：purpose 强校验（encryption/signing/authentication）
- **密文信封**：定长大端 + 变长长度前缀 + Base64 + magic 魔数 + AAD 纳入 GCM（§8.6）
- **HSM 适配**：`HsmGateway` 接口隔离厂商差异，软件实现兜底（D-2）
- **Nonce 唯一性**：96-bit 随机 + 全局计数器 + 防重用检测（D-2）
- **密钥状态机**：Active → Rotating → Archived → Destroyed
- **审计防篡改三层**：哈希链 + 独立 WORM + 审计链 SM2 签名（H-2）
- **四权分离 RBAC**：业务应用/审计合规/安全管理/合规封存复核互斥（§7）
- **ECB 处置**：默认拒绝，白名单 + 双人审批 + 强告警 + 禁用时间表（AC-15）

### FS 平台
- **幂等去重**：归一化函数 + UNIQUE 索引权威 + 409 终态解包（ADR-1/7）
- **分片断点续传**：任务级 + 分片级双状态机，StateCenter 强一致位点（§4.1）
- **审计哈希链 + Merkle 批签名**：每批 1000 条仅 1 次 HSM SM2 签名（§4.3）
- **对账状态机**：Sent → Matched / Mismatch / Timeout，保留单调序号防重放（§4.5）
- **WORM 迁移**：时间窗口 + 量阈值 + 幂等迁移（§6.3）
- **跨存储联合查询**：应用层组装，禁跨库 JOIN（A-5）
- **审计签名降级**：CRYPTO 端点未就绪时 PENDING_SIGN + 异步补签（A-3）

## 五、构建与运行

### 前置依赖
- JDK 17+
- Maven 3.8+
- MySQL 8.x / GoldenDB（DDL 见各服务 `src/main/resources/ddl/`）

### 编译
```bash
# 全量编译
mvn clean compile -DskipTests

# 仅编译 CRYPTO
mvn clean compile -pl crypto -DskipTests

# 仅编译 FS
mvn clean compile -pl fs -DskipTests
```

### 运行单服务
各服务为独立 Spring Boot 应用，指定 `spring.profiles.active` 启动：
```bash
cd crypto/crypto-service
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

## 六、HSM 说明

生产环境使用国密认证 HSM 硬件（FIPS 140-2 L3 + 认证 DRBG）。
开发/测试环境使用 `SoftwareHsmGateway`（BouncyCastle 软件实现）兜底，通过配置切换：

```yaml
crypto:
  hsm:
    provider: software  # software | vendor
```

## 七、文档

- [架构设计](docs/architecture.md)
- [部署指南](docs/deployment.md)
- CRYPTO 详细设计：`DD-INFR-01-CRYPTO-加密与密钥管理平台-v1.0.md`
- FS 详细设计：`DD-INFR-02-FS-统一文件传输平台-详细设计-v1.0.md`

## 八、版本

- v1.0.0 | 2026-08-17 | 初版，基于详细设计 v1.0 实现
