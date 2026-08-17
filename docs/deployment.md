# 部署指南

## 一、环境要求

| 组件 | 版本 | 用途 |
|------|------|------|
| JDK | 17+ | 运行时 |
| Maven | 3.8+ | 构建 |
| K8s | 1.28+ | 容器编排 |
| ArgoCD | 2.10+ | GitOps 部署 |
| GoldenDB / MySQL | 8.x | 业务库 + 审计索引库 |
| Redis Cluster | 7.x | DEK 包装密文缓存 |
| Kafka | 3.7+ | 事件/失效广播/审计同步 |
| MinIO | RELEASE.2024+ | WORM 审计存储 |
| Nacos | 2.3+ | 注册与配置中心 |
| APISIX | 3.8+ | API 网关 |
| HSM | 国密认证 + FIPS 140-2 L3 | 密钥存储与密码运算 |
| Prometheus + Grafana | - | 监控 |
| ELK | 8.x | 日志 |
| Jaeger | 1.55+ | 链路追踪 |

## 二、数据库初始化

### CRYPTO 业务库
```bash
mysql -u root -p < crypto/key-service/src/main/resources/ddl/01_key_metadata.sql
mysql -u root -p < crypto/key-service/src/main/resources/ddl/02_key_version.sql
mysql -u root -p < crypto/cert-service/src/main/resources/ddl/03_certificate.sql
mysql -u root -p < crypto/key-service/src/main/resources/ddl/04_audit_log_index.sql
mysql -u root -p < crypto/key-service/src/main/resources/ddl/05_crypto_policy.sql
```

### FS 业务库
```bash
for f in fs/fs-service/src/main/resources/ddl/*.sql; do
  mysql -u root -p < "$f"
done
```

> 审计库 `audit_record` 须部署在**独立实例**，仅授予 INSERT/SELECT 权限（FS 详设 §5.2 A-5）。

## 三、Docker 镜像构建

各服务 Dockerfile 位于 `crypto/deploy/docker/` 和 `fs/deploy/docker/`：

```bash
# 构建全部镜像
docker build -t crypto-service:1.0.0 -f crypto/deploy/docker/crypto-service.Dockerfile crypto/
docker build -t key-service:1.0.0 -f crypto/deploy/docker/key-service.Dockerfile crypto/
# ... 其余服务同理
```

## 四、K8s 部署

部署清单位于 `crypto/deploy/k8s/` 和 `fs/deploy/k8s/`：

```bash
kubectl apply -f crypto/deploy/k8s/ -n crypto
kubectl apply -f fs/deploy/k8s/ -n fs
```

### 副本与资源（CRYPTO 详设 §11.3）

| 组件 | 副本 | 资源 |
|------|------|------|
| crypto-service | ≥2 | 2C4G |
| key-service | ≥2 | 2C4G |
| cert-service | ≥2 | 1C2G |
| compliance | ≥2 | 1C2G |
| audit-sign-service | ≥2 | 2C4G |
| four-power-control | ≥2 | 1C2G |
| crypto-ops | ≥2 | 1C2G |
| HSM | 2~3（硬件主备） | - |

### 副本与资源（FS 详设 §7.1）

| 组件 | 副本 | 资源 |
|------|------|------|
| API Gateway | 3+（HPA） | 2C4G |
| Scheduler | 2 | 2C4G |
| Transfer Engine | 5+（HPA） | 4C8G |
| VirusScan Worker | 3+ | 4C8G |
| AuditService | 3 | 2C4G |
| Reconciliation | 2 | 2C4G |
| Lifecycle | 1 | 1C2G |
| StateCenter | 5（3 同城双 AZ + 2 仲裁） | 8C16G SSD |
| Kafka | 3 broker | 8C16G |

## 五、Nacos 配置

配置模板位于 `crypto/deploy/nacos/` 和 `fs/deploy/nacos/`。
敏感配置（HSM 连接、证书私钥路径）经 Vault 下发，不入 Nacos。

## 六、ArgoCD GitOps

```bash
argocd app create crypto-platform \
  --repo <git-repo-url> \
  --path crypto/deploy/argocd \
  --dest-server https://kubernetes.default.svc \
  --dest-namespace crypto
```

## 七、环境划分

| 环境 | 用途 | 发布策略 |
|------|------|----------|
| DEV | 开发自测 | 手动 |
| STAGING | 集成测试 | 自动 |
| PROD | 生产 | 金丝雀灰度（10%→50%→100%） |

## 八、HSM 配置

生产环境切换 HSM 厂商实现：

```yaml
crypto:
  hsm:
    provider: vendor       # software | vendor
    vendor:
      library-path: /opt/hsm/lib/libhsm.so
      slot: 0
      pin: ${HSM_PIN}      # 从 Vault 注入
```

开发环境使用软件兜底：
```yaml
crypto:
  hsm:
    provider: software
```

## 九、可观测性

| 维度 | 工具 | 指标 |
|------|------|------|
| Metrics | Prometheus + Grafana | QPS、P99 延迟、HSM 占比、DEK 缓存命中率 |
| Logs | ELK | 结构化日志，审计日志独立索引 |
| Traces | Jaeger (OpenTelemetry) | X-Trace-Id 全链路追踪 |
| Alerts | Grafana Alerting | 审计链断裂、HSM 故障、Nonce 重用、签名队列积压 |
