# CRYPTO — 加密与密钥管理平台 系统详细设计文档

> 模块编号：INFR-01（CRYPTO）
> 所属层级：INFR 基础技术组件层
> 文档版本：v1.1 ｜ 编制日期：2026-08-12 ｜ 修订说明：依据《CRYPTO 详细设计 研发设计评审报告》v1.0 整改高危项 H-1~H-3 ｜ 适用阶段：研发详细设计（阶段四）
> 上游依据：《CRYPTO 加密与密钥管理平台 概要设计》v1.1（已通过二次评审）、《CRYPTO 加密与密钥管理平台 PRD》v1.1（审定稿）
> 架构约束：《技术架构设计文档》v1.0、《应用架构设计文档》v1.0、《数据架构设计文档》v1.0、《安全架构设计文档》v1.0
> 评审依据：《CRYPTO 详细设计 研发设计评审报告》v1.0（高危 H-1~H-3、中危 M-1~M-6、低危 L-1~L-5）
> 说明：本详细设计将概要设计各模块细化至**可编码实现与测试验收**粒度（类/接口签名、数据表 DDL、时序、异常处理、配置项、测试要点）。

---

## 〇、文档说明

### 0.0 修订记录表

| 版本 | 日期 | 修订内容 | 依据 |
|------|------|----------|------|
| v1.0 | 2026-08-12 | 初稿，基于概要设计 v1.1 细化各模块详细设计 | 《概要设计》v1.1（二次评审通过） |
| v1.1 | 2026-08-12 | 按《研发设计评审报告》整改高危项：**H-1**（HsmGateway 适配层厂商差异隔离 + MockHsmGateway）、**H-2**（DEK 缓存每实例本地进程缓存 + 失效广播兜底 + Redis 禁持久化）、**H-3**（在途事务原子性 operation_txn_log 实现级定义 + 重放/回滚判定） | 《CRYPTO 详细设计 研发设计评审报告》v1.0 |

### 0.1 编制目的

本详细设计文档将《概要设计》v1.1 中已通过二次评审的设计进一步细化为**研发可直接编码实现、测试可直接验收的规格**，包括：微服务类/接口定义、Protobuf 与 REST 契约、数据库 DDL、关键时序、异常与错误码、配置项、部署与测试映射。

### 0.2 编制原则

- **逐项承接**：概要设计 §3 模块设计、§4 关键流程、§5 数据模型、§6 接口、§7 安全设计、§10 验收映射全部落到详细设计。
- **契约优先（API First）**：所有对外接口先定义 Protobuf/REST 契约，再实现。
- **安全默认**：默认拒绝、最小权限、一密钥一用途、防篡改审计、四权分离贯穿所有模块。
- **可测试**：每条关键流程均给出时序与验收点，与 AC 映射。

### 0.3 术语与缩写

沿用概要设计 §0.3。新增：`DD`（Detailed Design）、`UDM`（统一数据模型）、`NRE`（Nonce 重用）。

---

## 一、系统与代码结构总览

### 1.1 代码仓库与模块组织

采用**单一主仓 + 多模块**组织，分支按 GitFlow 管理。

```
crypto-platform/
├── crypto-api/            # Protobuf/接口契约（共享，多语言）
│   ├── proto/             # gRPC 定义（.proto）
│   └── openapi/           # REST OpenAPI 定义（管理台）
├── crypto-sdk/            # 多语言 SDK（java-sdk / go-sdk / python-sdk）
├── crypto-service/        # 加密服务（服务端）
├── key-service/           # 密钥管理服务
├── cert-service/          # 证书管理服务
├── compliance/            # 合规与策略服务
├── audit-sign-service/    # 审计签名服务（子设计 A）
├── four-power-control/    # 四权分离服务（子设计 B）
├── crypto-ops/            # 运维控制台后端 + 前端
├── crypto-common/         # 公共库（错误码/工具/审计SDK/HSM适配）
└── deploy/                # K8s/Dockerfile/ArgoCD/配置模板
```

### 1.2 技术栈约束（承接概要设计 §2.3）

| 领域 | 约束 |
|------|------|
| 语言/框架 | Java 17 + Spring Boot 3.x + Spring Cloud（服务端）；SDK 另含 Go/Python |
| RPC | gRPC + Protobuf v3 |
| 网关 | APISIX（TLS 1.3 / TLCP 双证书） |
| 注册/配置 | Nacos |
| 消息 | Kafka（事件、失效广播、审计同步） |
| 缓存 | Redis Cluster（仅 KEK 包装密文，明文仅进程内存） |
| 数据库 | GoldenDB（强一致） |
| 审计存储 | MinIO + WORM |
| 密钥存储 | HSM（国密认证 + FIPS 140-2 L3 + 认证 DRBG） |
| 调度 | DolphinScheduler |
| 可观测 | Prometheus + Grafana + ELK + Jaeger（OpenTelemetry） |

### 1.3 HsmGateway 适配层详细设计（v1.1 新增，整改 H-1）

> 解决"HSM 厂商差异隔离不充分"问题：定义统一 SPI 契约，隔离厂商实现差异，提供 MockHsmGateway 支持并行开发与自测。

#### 1.3.1 适配分层

```
业务服务（crypto-service / key-service / audit-sign-service / cert-service）
        │ 只依赖 HsmGateway SPI（面向接口编程，不感知厂商）
        ▼
  HsmGateway（crypto-common 中的 SPI 抽象层）
   ├── 统一能力契约：密钥生成 / DEK 解包重包装 / 签名验签 / DRBG / Nonce 计数器 / 主备切换
   ├── 统一数据类型：KeyMaterial、EnvelopeCtx、SignResult（屏蔽厂商数据结构）
   └── 统一异常：HsmException（厂商错误码归一化为平台错误码）
        │
        ├──► HsmVendorAdapterA（厂商 A，PKCS#11 / 专有 API）
        ├──► HsmVendorAdapterB（厂商 B）
        └──► MockHsmGateway（进程内模拟，开发/测试用）
```

#### 1.3.2 HsmGateway SPI 契约（Java 接口）

```java
public interface HsmGateway {
    // 密钥能力
    KeyMaterial generateKey(KeySpec spec);          // DRBG 生成，私钥不出 HSM
    UnwrappedDek unwrapDek(WrappedDek wrapped, KekRef kek);  // KEK 解包 DEK（内存短暂持有）
    WrappedDek rewrapDek(UnwrappedDek dek, KekRef newKek);   // 重包装（轮换用）
    // 密码运算
    byte[] encrypt(CipherSpec spec, byte[] data, UnwrappedDek dek, byte[] aad);
    byte[] decrypt(CipherSpec spec, byte[] data, UnwrappedDek dek, byte[] aad);
    SignResult sign(SignSpec spec, byte[] digest, KeyRef key);
    boolean verify(SignSpec spec, byte[] digest, byte[] signature, KeyRef key);
    // 随机数与 Nonce
    byte[] drbg(int len);                           // 认证 DRBG
    NonceContext nextNonce(String counterDomain);   // 96-bit 随机+全局计数器（NRE 防重用）
    // 高可用
    HealthStatus health();                          // 主备健康/仲裁状态
    // 生命周期
    void destroyKey(KeyRef key);                    // HSM 物理销毁
}

/** 厂商适配器 SPI：厂商实现此接口，注册到工厂 */
public interface HsmVendorAdapter extends HsmGateway {
    String vendorName();               // 如 "CipherTrust" / "Sansec"
    boolean supports(KeySpec spec);    // 能力声明（必选/可选能力探测）
    List<Capability> capabilities();   // 返回支持的算法/模式/主备同步能力清单
}
```

#### 1.3.3 能力声明与必选/可选能力

| 能力 | 必选 | 说明 |
|------|:---:|------|
| 密钥生成（DRBG） | ✅ | 认证 DRBG，私钥不出 HSM |
| DEK 解包/重包装 | ✅ | 轮换与缓存核心 |
| 对称加解密（SM4/AES-GCM/CBC） | ✅ | 仅白名单模式 |
| 签名验签（SM2/RSA-PSS） | ✅ | 一密钥一用途 |
| Nonce 计数器（NRE 防重用） | ✅ | 随机+全局计数器 |
| 主备同步/故障切换 | ✅ | 双活密钥卷 + 实时复制（对齐 AC-10/13） |
| 透明加密（TDE） | 可选 | 后置能力 |

#### 1.3.4 MockHsmGateway（开发/测试替身）

- **用途**：HSM 未到位时供各服务并行开发与自测；CI 单测/集成测试的确定性替身。
- **实现要点**：进程内模拟 DRBG（线程安全）、Nonce 计数器（单调递增 + NRE 检测）、密钥状态机、SM4/AES/SM2 运算（调用 JCE/BouncyCastle）、主备切换事件模拟。
- **与真实 HSM 的差异清单**：性能（无硬件加速）、并发上限、物理安全属性——**不作为性能/安全验收依据**，验收仍以真实 HSM + 压测为准。
- **切换开关**：`crypto.common.hsm.mock=true`（Nacos 配置），测试环境默认启用，生产环境强制禁用。

#### 1.3.5 厂商接入清单（待确认 §14 D2 承接）

- 首批接入厂商与型号需技术负责人确认（满足国密认证、FIPS 140-2 L3、DRBG 认证、主备共享密钥卷能力）。
- 每个厂商实现 `HsmVendorAdapter`，经工厂 `HsmGatewayFactory` 按配置装配，隔离于业务代码。

---

## 二、`crypto-service` 加密服务详细设计

### 2.1 职责边界（承接概要设计 §3.2、§3.3.7）

- 负责：参数校验、调用方权限校验、算法-用途白名单校验、密文信封组装/解析、密码运算编排、审计埋点。
- 不负责：KeyVersion 定位、密钥状态校验（归 `key-service`）、实际密码运算（归 HSM）。
- 不直接读写密钥元数据表，一律经 `key-service` 获取密钥上下文。

### 2.2 Protobuf 契约（crypto.proto，节选核心）

```protobuf
syntax = "proto3";
package crypto.v1;
import "common.proto";

message EncryptRequest {
  bytes plaintext = 1;
  string key_id = 2;
  string algorithm = 3;   // SM4 / AES-256 / SM2...
  string mode = 4;        // GCM / CBC（ECB 平台层拒绝）
  bytes aad = 5;          // 附加认证数据（信封元数据纳入 AAD）
  map<string,string> ctx = 6; // 审计上下文（caller、业务场景）
}
message EncryptResponse {
  CiphertextEnvelope envelope = 1; // 密文信封（含 KeyId+Version+算法+模式+IV/Nonce+authTag）
}

message DecryptRequest {
  CiphertextEnvelope envelope = 1;
  bytes aad = 2;
}
message DecryptResponse { bytes plaintext = 1; }

message SignRequest { bytes data = 1; string key_id = 2; }
message SignResponse { bytes signature = 1; }
message VerifyRequest { bytes data = 1; bytes signature = 2; string key_id = 3; }
message VerifyResponse { bool valid = 1; }

message HashRequest { bytes data = 1; string algorithm = 2; } // SM3 / SHA-256
message HashResponse { bytes digest = 1; }
message HmacRequest { bytes data = 1; string key_id = 2; string algorithm = 3; }
message HmacResponse { bytes mac = 1; }

message CiphertextEnvelope {
  bytes magic = 1;        // 固定魔数标识版本（定长，大端）
  string key_id = 2;
  int32 key_version = 3;  // 定位依据
  string algorithm = 4;
  string mode = 5;
  bytes iv_nonce = 6;     // HSM DRBG 生成
  bytes ciphertext = 7;   // Base64
  bytes auth_tag = 8;     // GCM 认证标签
  int32 envelope_format_version = 9; // 信封格式版本（SDK 兼容）
}
```

### 2.3 服务类与关键方法（Java）

```java
@Service
public class CryptoServiceImpl implements CryptoService {
    private final KeyServiceClient keyClient;   // 经 key-service 获取密钥上下文
    private final HsmGateway hsmGateway;         // HSM 适配（crypto-common）
    private final PolicyServiceClient policyClient; // 白名单校验
    private final AuditSink auditSink;           // 审计写入端

    // 参数 + 权限 + 白名单三校，再编排 HSM
    public EncryptResponse encrypt(EncryptRequest req) {
        // ① 参数校验：algorithm/mode 合法、mode != ECB（除非白名单且满足双人审批+强告警）
        // ② 权限校验：调用方凭据有效（IAM 签发，仅校验）
        // ③ 白名单校验：algorithm-purpose 组合通过 policyClient
        // ④ 经 keyClient.getActiveKeyContext(keyId) 拿当前 Active KeyVersion + DEK 包装密文
        // ⑤ 信封元数据组装后作为 AAD；DEK 缓存未命中 → hsmGateway.wrap/unwrap + 运算
        // ⑥ 组装 CiphertextEnvelope 返回；写审计（op=encrypt）
    }
}
```

### 2.4 关键设计点

- **Nonce 唯一性**：`iv_nonce` 采用 96-bit "随机 + 全局计数器"组合，计数器由 HSM 侧维护单调递增（承接 D-2）；HSM 适配层附带防重用检测（NRE 检测）。
- **信封 AAD 认证**：`magic/key_version/algorithm/mode/iv_nonce` 全部纳入 GCM AAD（承接 D-3），防止篡改版本号指向已销毁密钥。
- **解密前状态校验**：解密路径由 `key-service` 返回密钥状态；若为 `Destroyed/Revoked` 直接拒绝（返回 `KEY_DESTROYED`）。
- **ECB 处理**：默认拒绝；仅白名单内系统可用，且需满足"最高权限双人审批 + 系统级强告警 + 禁用时间表 + 每次审计"（承接 H-1/D-1、AC-15）。

---

## 三、`key-service` 密钥管理详细设计

### 3.1 职责边界

- 负责：KeyVersion 定位、密钥状态校验、DEK 包装密文分发、密钥全生命周期管理、依赖检测。
- 不做密码运算；密钥本体（明文/私钥）不落数据库，仅存于 HSM。

### 3.2 Protobuf 契约（key.proto，节选）

```protobuf
service KeyService {
  rpc CreateKey(CreateKeyRequest) returns (KeyDetail);
  rpc ListKeys(ListKeysRequest) returns (ListKeysResponse);
  rpc GetKeyDetail(GetKeyDetailRequest) returns (KeyDetail);
  rpc RotateKey(RotateKeyRequest) returns (KeyDetail);      // 双人复核后触发
  rpc DestroyKey(DestroyKeyRequest) returns (DestroyResponse); // 双人复核+依赖检测
  rpc EnableKey/DisableKey/RevokeKey(...) returns (...);
  rpc GetKeyContext(GetKeyContextRequest) returns (KeyContext); // 供 crypto-service 调用
}
message KeyContext {
  string key_id = 1;
  int32 active_version = 2;
  string key_status = 3;       // Active/Rotating/Archived
  bytes wrapped_dek = 4;       // KEK 包装密文
  bytes kek_id = 5;            // 当前保护 KEK 标识
}
```

### 3.3 密钥生命周期状态机（承接概要设计 §3.3.4）

```
Create(Active,v1) → Rotate → (新Version Active) 旧Version: Active→Rotating→Archived→Destroyed
状态校验规则：
  Active    : 按用途白名单允许加解密/签名验签
  Rotating  : 仅旧版本可解密（配合新版本加密）
  Archived  : 仅可解密，禁止新加密或签名
  Destroyed : 拒绝一切操作
```

### 3.4 关键流程与算法

#### 3.4.1 创建密钥
```
管理员A 提交 createKey(domain,algo,purpose,validDays)
  → purpose 强制单选（encryption/signing/authentication），一密钥一用途校验
  → 算法-用途白名单校验（拒绝弱参数、弱随机数）
  → HSM.generateKey()（DRBG 生成，私钥永不出 HSM）
  → 写入 key_metadata + key_version(v1, Active)，返回 KeyId
```

#### 3.4.2 轮换密钥
```
SCHED 触发 / 管理员手动 → 双人复核
  → HSM 生成新 Version DEK，标记 Active；旧 Version → Rotating（宽限期内可解密）
  → 发布新 Version 到 DEK 缓存；Kafka 广播 "KeyId+Version 失效"（旧版本）
  → 宽限期结束（默认配置）→ 旧 Version → Archived
  → 完整审计（旧/新 Version）[key_rotated]
```

#### 3.4.3 销毁密钥
```
管理员A 发起销毁(指定 KeyVersion)
  → 活跃数据依赖检测：①密文引用登记查询 ②存量密文版本扫描 → 生成依赖清单
  → 存在活跃依赖 → 阻断返回依赖清单
  → 无依赖/已确认迁移 → 待复核
  → 管理员B 复核确认
  → HSM 物理销毁 + 数据库逻辑销毁；Kafka 广播失效
  → 状态=Destroyed，不可恢复；留双人审计 [key_destroyed]
```

### 3.5 幂等与事务（承接 §2.2.1 在途事务原子性）

#### 3.5.1 operation_txn_log 表 DDL（v1.1 新增，整改 H-3）

> 每个密码/密钥操作在进入 HSM **前**写入平台侧事务日志，作为"在途事务重放/回滚"的实现依据。

```sql
CREATE TABLE operation_txn_log (
  idempotency_key VARCHAR(128) NOT NULL,   -- 幂等键（Idempotency-Key）
  trace_id        VARCHAR(64)  NOT NULL,   -- 全链路追踪
  op_type         VARCHAR(32)  NOT NULL,   -- encrypt/decrypt/rotate/destroy/sign...
  key_id          VARCHAR(64),
  key_version     INT,
  req_digest      CHAR(64)     COMMENT '请求参数摘要（SM3），用于比对重放一致性',
  txn_status      ENUM('PENDING','IN_FLIGHT','COMMITTED','ROLLED_BACK') NOT NULL,
  result          TEXT         COMMENT 'HSM 返回结果序列化（COMMITTED 时记录）',
  err_code        VARCHAR(32)  COMMENT '失败原因（ROLLED_BACK 时记录）',
  created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (idempotency_key),          -- 幂等唯一约束，杜绝重复副作用
  KEY idx_trace (trace_id), KEY idx_status (txn_status, updated_at)
) COMMENT='在途事务日志（进入HSM前写入）';
```

#### 3.5.2 三态处理规则（整改 H-3）

| 事务状态 | 判定依据 | 切换后处置 |
|----------|----------|-----------|
| `COMMITTED` | 日志已写、HSM 已返回结果 | 视为完成，正常返回缓存结果（`result` 字段） |
| `IN_FLIGHT` | 日志已写、HSM 未返回/连接中断 | 用 `idempotency_key` 调 HSM 幂等查询：①已提交→转 COMMITTED 返回；②未执行→重放执行；③执行中→等待/超时后回滚 |
| `PENDING` | 日志已写、未开始调 HSM | 切换后按幂等键重试执行 |
| `ROLLED_BACK` | 判定结果不确定 | 返回失败 + 明确错误码，业务方按需重试 |

#### 3.5.3 重放/回滚判定逻辑（伪代码）

```
onSwitchComplete(key, txn):
  if txn.status == COMMITTED: return txn.result
  if txn.status == ROLLED_BACK: return error(txn.err_code)
  # IN_FLIGHT / PENDING
  st = hsm.probeResult(txn.idempotency_key)      # HSM 侧幂等查询
  if st == COMMITTED:
     txn.status = COMMITTED; txn.result = st.result; return result
  elif st == NOT_FOUND:
     if 切换前已开始执行(IN_FLIGHT): redo = hsm.retry(txn)   # 重放
     else: redo = hsm.execute(txn)                            # 重试
     txn.status = COMMITTED; txn.result = redo; return redo
  else: # 执行中/不确定
     txn.status = ROLLED_BACK; txn.err_code = "TX_UNCERTAIN"; return error
```

> 关键约束：`idempotency_key` 为主键唯一约束，保证重放/重试不产生重复副作用（如重复生成密钥、重复扣减）。HSM 侧需支持按幂等键的 `probeResult` 查询能力（纳入 HsmGateway SPI，见 §1.3.2）。

#### 3.5.4 纳入容灾演练

- 故障切换演练场景（对齐 AC-10/AC-13）：构造 `IN_FLIGHT` 事务 → 触发 HSM 主节点故障 → 验证切换后按上述规则重放/回滚、结果确定、`idempotency_key` 无重复副作用。
- 演练通过标准：切换期间加解密 P99≤50ms、RPO=0（密钥卷一致）、在途事务结果确定。

---

## 四、`cert-service` 证书管理详细设计

### 4.1 职责与证书类型（承接 §3.4.3）

| 证书类型 | type | 轮换周期 | 到期提醒 | 特殊策略 |
|----------|------|----------|----------|----------|
| TLS 传输 | TLS | 默认 2 年 | 提前 30 天 | 支持国际算法 |
| TLCP 传输 | TLCP | 默认 2 年 | 提前 30 天 | 国密套件 |
| 审计签名 | audit-sign | 365 天 | 提前 60 天 | 归档永不物理删除 |
| CA | CA | 长周期 | - | 根 CA 离线、签名密钥入 HSM |

### 4.2 接口与状态机

```
issueCert(csr, type, validity) → renewCert(certId) → revokeCert(certId, reason) → Expired
状态：Active → Renewing → Revoked / Expired / Archived
验证：CRL + OCSP 双通道
```

### 4.3 双证书配置

`configureDualCert(profile)` 生成 TLS + TLCP 两套证书，经 APISIX 按客户端能力协商选择套件；密钥对在 HSM 内生成，私钥不出 HSM。

---

## 五、`compliance` 合规与策略服务详细设计

### 5.1 策略配置项（Nacos 下发 + crypto_policy 表）

| policy_key | 默认值 | 说明 |
|------------|--------|------|
| `algo.whitelist` | SM2/SM3/SM4/AES-256/SHA-256 | 算法白名单 |
| `purpose.whitelist` | encryption/signing/authentication | 一密钥一用途 |
| `mode.whitelist` | GCM/CBC | 对称模式白名单（无 ECB） |
| `ecb.whitelist` | 空 | ECB 白名单系统（变更需最高权限+双人审批） |
| `ecb.disable_deadline` | ≤6个月 | ECB 禁用时间表 |
| `rotate.period` | 90天 | 密钥轮换周期 |
| `audit.worm.enabled` | true | WORM 审计开关 |
| `alert.threshold.*` | - | 告警阈值 |

### 5.2 审计防篡改三层组合（承接 §3.5.1、H-2）

| 层 | 机制 | 实现 |
|----|------|------|
| 1 | 哈希链 | audit 写入端：每条日志含 `prev_hash`，篡改任一节点破坏链完整性 |
| 2 | 独立 WORM | MinIO Object Lock（`WRITE_ONCE_READ_MANY`），数据库禁审计表 DELETE/DROP |
| 3 | 审计链 SM2 签名 | `audit-sign-service` 周期（≤1天）批量签名，复用 `KMS_SM2_Sign` |

- 审计日志主体存独立 WORM 平台，与 CRYPTO 数据库隔离。
- 导出前执行哈希链完整性校验，导出文件附链完整性证明（承接 PRD §6.2）。
- 四权在审计日志上映射：写入=系统进程；查询/导出=审计合规人员；无任何角色可删除/封存（封存映射为"标记封存"，数据保留）。

---

## 六、`audit-sign-service` 审计签名服务详细设计（子设计 A）

### 6.1 契约

```protobuf
service AuditSignService {
  rpc KmsSm2Sign(SignReq) returns (SignResp);   // 审计记录摘要签名
  rpc VerifyChain(VerifyChainReq) returns (VerifyChainResp); // 整链验签
}
message SignReq {
  bytes message_hash = 1;  // 审计记录摘要（SM3）
  string key_id = 2;
  int32 key_version = 3;   // 可空，默认当前 Active
}
message SignResp { bytes signature = 1; string key_id=2; int32 key_version=3;
  string cert_sn=4; bytes r=5; bytes s=6; string audit_ref=7; }
message VerifyChainReq { repeated ChainNode nodes = 1; } // 含节点哈希+签名+cert_sn
```

### 6.2 关键设计

- 审计 SM2 私钥仅存 HSM，签名运算在 HSM 内完成，私钥永不落盘/不出硬件/不网络传输（REQ-K1/K2）。
- 一钥一用：审计签名密钥仅签名与验签（REQ-U8）。
- 证书轮换（365 天 + 泄露即时 + 例行）：新版本签发，旧证书转"轮换中"（宽限 90 天，仅验签）→"已归档"（长期验签，永不物理删除）。
- **整链验签**：①重算哈希比对前节点哈希 ②逐节点用对应版本公钥验签 ③校验证书链+CRL/OCSP；任一失败 → 判定链不可信 → P0 告警 + 不可变审计 + 阻断失败区间证据采信（AC-9.3）。
- 对外发布验签公钥与证书链，支持机构按 P1-4 交叉验签。

### 6.3 批量签名调度

DolphinScheduler 周期任务（默认每日），拉取 WORM 中新增审计链块，批量调 `KmsSm2Sign`，签名随链节点写回 WORM（`audit_ref` 关联）。

---

## 七、`four-power-control` 四权分离详细设计（子设计 B）

### 7.1 RBAC 四权矩阵（承接 §3.7.1，作用对象=审计/敏感数据）

| 角色 | W写 | R查 | E导出 | D封存 | 说明 |
|------|:-:|:-:|:-:|:-:|------|
| 业务应用 | ✅ | | | | 仅写入 |
| 审计/合规人员 | | ✅ | ✅ | | 查询+导出（导出需链校验） |
| 安全管理员 | | ✅ | | ✅发起 | 不能单独完成 |
| 合规封存复核人 | | ✅ | | ✅审批 | 双人闭环、与发起人互斥 |
| 运维工程师 | | ✅受控 | | | 无导出/写/封存 |
| 超级管理员 | | ✅受控 | | | 有授权管理，无导出无物理删除 |
| 机构/监管 | | ✅白名单 | | | 只读 |

**互斥规则**：W⊕E、W⊕D、E⊕D、发起⊕审批。

### 7.2 越权拦截三层叠加

1. 接口层断言（注解 `@FourPowerCheck`）；
2. 服务间身份（mTLS + 服务账号）；
3. 数据库最小权限（禁 DELETE/DROP 高权）。

任何未授权（角色，操作，资源）组合 → 100% 拒绝 + 记录失败审计（AC-9.4）。

### 7.3 合规封存流程（承接 §4.5）

```
封存申请（安全管理员，范围+原因+依据）
  → 活跃依赖/引用校验 → 影响清单 → 待审批
  → 复核人（第二人）审批：同意→逻辑封存(Sealed,只读追溯,禁导出/改写/物理删除) / 驳回→记录原因终止
  → 生成封存证书/审计记录（双人信息、时间、数据指纹）→ 合规封存区，永不物理删除
```

---

## 八、数据模型详细设计（DDL 级）

> 与概要设计 §5.1 对齐，补充索引与约束。库为 GoldenDB（MySQL 兼容方言）。

### 8.1 key_metadata

```sql
CREATE TABLE key_metadata (
  key_id      VARCHAR(64)  NOT NULL PRIMARY KEY,
  domain      VARCHAR(32)  NOT NULL,
  algorithm   VARCHAR(32)  NOT NULL,
  purpose     ENUM('encryption','signing','authentication') NOT NULL,
  status      ENUM('Active','Rotating','Archived','Destroyed') NOT NULL DEFAULT 'Active',
  key_type    ENUM('RK','KEK','DEK','SignKey','AuditKey') NOT NULL,
  kek_id      VARCHAR(64)  COMMENT '保护本密钥的KEK',
  valid_days  INT          NOT NULL,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_domain (domain), KEY idx_purpose (purpose)
) COMMENT='密钥元数据';
```

### 8.2 key_version

```sql
CREATE TABLE key_version (
  id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
  key_id                 VARCHAR(64) NOT NULL,
  key_version            INT NOT NULL,
  key_status             ENUM('Active','Rotating','Archived','Destroyed') NOT NULL,
  activated_at           TIMESTAMP,
  archived_at            TIMESTAMP,
  envelope_ref           TEXT COMMENT '密文信封引用（密钥本体在HSM）',
  dependent_cipher_count BIGINT NOT NULL DEFAULT 0 COMMENT '依赖密文计数（销毁检测）',
  UNIQUE KEY uk_key_version (key_id, key_version),
  KEY idx_status (key_status)
) COMMENT='密钥版本';
```

### 8.3 certificate

```sql
CREATE TABLE certificate (
  cert_id            VARCHAR(64) PRIMARY KEY,
  cert_sn            VARCHAR(64) NOT NULL,
  subject            VARCHAR(128), issuer VARCHAR(128),
  algorithm          VARCHAR(32),
  type               ENUM('TLS','TLCP','audit-sign','CA') NOT NULL,
  valid_from         TIMESTAMP, valid_to TIMESTAMP,
  status             ENUM('Active','Renewing','Revoked','Expired','Archived') NOT NULL,
  crl_distribution   VARCHAR(255), ocsp_url VARCHAR(255),
  UNIQUE KEY uk_cert_sn (cert_sn), KEY idx_type (type), KEY idx_valid_to (valid_to)
) COMMENT='证书';
```

### 8.4 audit_log（存 WORM，DDL 仅供检索视图）

```sql
-- 审计日志实体写入独立 WORM 平台（MinIO Object Lock），DB 侧仅存检索索引/视图
CREATE TABLE audit_log_index (
  log_id      VARCHAR(64) PRIMARY KEY,
  op_type     VARCHAR(32) NOT NULL,
  key_id      VARCHAR(64), key_version INT,
  caller      VARCHAR(64), algorithm VARCHAR(32), mode VARCHAR(16),
  result      ENUM('success','failure') NOT NULL, cost_ms BIGINT,
  prev_hash   CHAR(64), signature TEXT, cert_sn VARCHAR(64),
  created_at  TIMESTAMP NOT NULL,
  KEY idx_op (op_type, created_at), KEY idx_key (key_id)
) COMMENT='审计检索索引（主体存WORM）';
```

> 审计主体写入 WORM（只追加、Object Lock `WRITE_ONCE_READ_MANY`）；DB 侧 `audit_log_index` 仅提供检索视图，禁止 DELETE/DROP 高权。

### 8.5 crypto_policy

```sql
CREATE TABLE crypto_policy (
  policy_key   VARCHAR(64) PRIMARY KEY,
  policy_value TEXT NOT NULL,
  scope        VARCHAR(64) DEFAULT 'global',
  updated_by   VARCHAR(64), updated_at TIMESTAMP,
  approval_by  VARCHAR(64) COMMENT '双人审批人'
) COMMENT='策略配置（变更走双人审批）';
```

### 8.6 密文信封编码规范（承接 §5.2、L-4）

- 定长字段固定大端字节序；变长字段"长度前缀 + 值"；统一 Base64；`magic` 固定魔数标识版本。
- 信封元数据（Version/IV/Nonce/算法标识）纳入 GCM AAD 认证保护。
- SDK 主版本间信封格式向前兼容，支持滚动升级。

---

## 九、接口汇总与错误码

### 9.1 对外接口矩阵

| 接口 | 协议 | 归属 |
|------|------|------|
| encrypt/decrypt/sign/verify/hash/hmac/seal/encryptFile/decryptFile | gRPC | crypto-service |
| createKey/listKeys/getKeyDetail/rotateKey/destroyKey/enable/disable/revoke/getKeyContext | gRPC | key-service |
| issueCert/verifyCert/renewCert/revokeCert/getCertChain/exportCert/configureDualCert | gRPC/REST | cert-service |
| kmsSm2Sign/verifyChain | gRPC | audit-sign-service |
| 四权校验/封存审批流 | REST | four-power-control / crypto-ops |
| 策略配置 | REST | compliance |

### 9.2 统一错误码

| code | HTTP/gRPC | 说明 |
|------|-----------|------|
| `KEY_NOT_FOUND` | NOT_FOUND | 逻辑密钥不存在 |
| `KEY_DESTROYED` | FAILED_PRECONDITION | 密钥已销毁/吊销，拒绝 |
| `KEY_VERSION_INVALID` | INVALID_ARGUMENT | 信封 Version 定位失败 |
| `ALGO_DISABLED` | PERMISSION_DENIED | 算法/模式被白名单拒绝（含 ECB） |
| `PURPOSE_MISMATCH` | INVALID_ARGUMENT | 密钥用途不符（一密钥一用途） |
| `AUTH_FAILED` | UNAUTHENTICATED | 凭据校验失败 |
| `PERMISSION_DENIED` | PERMISSION_DENIED | 越权（四权拦截） |
| `NONCE_REUSE` | FAILED_PRECONDITION | GCM Nonce 重用检测 |
| `AUDIT_CHAIN_BROKEN` | INTERNAL | 审计链完整性校验失败 |
| `ACTIVE_DEPENDENCY` | FAILED_PRECONDITION | 存在活跃依赖，阻断销毁/封存 |
| `DUPLICATE_IDEMPOTENCY` | ALREADY_EXISTS | 幂等键重复 |

### 9.3 幂等与追踪

- `Idempotency-Key` 请求头：重放不产生重复副作用。
- `X-Trace-Id` 全链路追踪（OpenTelemetry + Jaeger）。

---

## 十、安全设计落地清单

| 安全项 | 详细设计落地 |
|--------|--------------|
| ECB 处置 | 白名单 + 双人审批 + 强告警 + 禁用时间表 + 每次审计（AC-15） |
| 审计防篡改 | 哈希链 + 独立 WORM + 审计链 SM2 签名三层（H-2、AC-8） |
| 密钥版本映射 | 密文信封 KeyId+Version 定位（H-3） |
| CSPRNG | HSM DRBG，SDK 禁自生成（H-4、AC-14） |
| 分层密钥 | RK→KEK→DEK/签名密钥（M-1） |
| 一密钥一用途 | purpose 强校验 + 白名单（AC-16） |
| HSM 主备 | 双活密钥卷 + 实时复制 RPO=0，故障分级（§2.2.1、AC-10/13） |
| HSM 适配隔离 | HsmGateway SPI + 厂商适配器 + MockHsmGateway（§1.3、H-1） |
| DEK 缓存 | 每实例本地进程缓存 + TTL≤5min + 失效广播尽力通知+TTL兜底 + 禁持久化（§11.0、H-2、D-4） |
| 在途事务 | operation_txn_log 三态处理 + 幂等键唯一约束 + 重放/回滚（§3.5、H-3） |
| Nonce 唯一 | 随机+全局计数器 + HSM 防重用检测（D-2） |
| 信封 AAD | 元数据纳入 GCM AAD（D-3） |
| 审计签名私钥 | 永不离开 HSM（D-5） |
| 泄露预警 | 多信号融合降低误报（D-6、M-2） |
| SDK 安全基线 | 不落盘、不日志关联、校验信封、版本兼容（L-3） |

---

## 十一、非功能与部署设计

### 11.0 DEK 缓存详细设计（v1.1 新增，整改 H-2）

> 解决"DEK 缓存一致性与失效广播边界未细化"问题：明确缓存形态、实例边界、失效机制与可靠兜底。

#### 11.0.1 缓存存储形态与实例边界

| 项 | 设计 | 说明 |
|----|------|------|
| 持久化/Redis | **仅存 DEK 的 KEK 包装密文**（与密文信封一致），不落明文 DEK | Redis 被攻破仅泄露包装密文，明文 DEK 仍在 HSM 保护下 |
| 明文 DEK | **每实例本地进程内存缓存**（非共享），用于高并发加解密 | 各 K8s Pod 各自持有本地明文缓存，互不共享 |
| TTL | 默认 ≤ 5 分钟（可配），到期自动清除并重新解包 | 最终安全边界 |
| 容量上限 | LRU 淘汰 + 容量上限 | 防止明文密钥大量驻留内存 |

#### 11.0.2 失效广播机制（尽力通知 + TTL 兜底）

```
key-service 发生 轮换/吊销/销毁
  → Kafka 广播 "KeyId+Version 失效"（partition 按 keyId 路由）
  → 各服务实例监听消费 → 立即清除本地 DEK 缓存
  └ 消费失败（网络/进程重启错过消息）：
      ├ 重试：Kafka 消费重试（默认 3 次，退避）
      ├ 死信：仍失败 → 写入 DLQ 死信主题，后台补偿任务扫描清理
      └ 兜底：TTL 到期强制清除 —— TTL 是最终安全边界，即使广播丢失也不会无限滞留
```

- **一致性模型**：失效广播为"尽力通知"，**不保证强一致**；最终一致性由 TTL 兜底保证。已吊销/销毁密钥的最长残留时间为 TTL（≤5min），符合 REQ-S4/REQ-UW4 的安全要求。
- **消费可靠性**：`key-service` 与消费方约定 `Kafka 失效主题` 的投递语义（at-least-once），消费方按 KeyId+Version 幂等处理（重复广播无害）。

#### 11.0.3 Redis 禁持久化与防 dump 配置（整改 H-2）

| 项 | 配置 |
|----|------|
| 禁持久化 | DEK 缓存 key 存**专用 Redis DB 实例**（非共享库），该实例**关闭 AOF 与 RDB**（`appendonly no` / `save ""`），杜绝明文/包装密文落盘 |
| 防 dump | 禁用 `debug`/`object` 命令，最小权限账户（仅 `GET/SET/EXPIRE/DEL`） |
| 网络隔离 | DEK 缓存 Redis 与业务数据 Redis 逻辑隔离，最小访问白名单 |
| 日志脱敏 | 任何日志不得打印明文 DEK、KeyId 与密文关联（对齐 L-5） |

#### 11.0.4 性能与安全平衡

- 高并发 DEK 加解密在**进程内存明文缓存**上执行（命中即不调 HSM），仅缓存未命中或关键操作（密钥生成、KEK 解包/重包装、签名私钥运算）实时过 HSM。
- 多实例各自持有本地缓存，虽存在轻微重复解包开销，但换取**缓存一致性与安全边界**的可控性（整改 H-2 核心决策）。

### 11.1 性能与容量

| 指标 | 目标 |
|------|------|
| 加解密 P99 | ≤ 50ms |
| 签名验签 P99 | ≤ 30ms |
| 密码服务 QPS | ≥ 5,000（集群） |
| HSM 实时占比 | 约 20%（压测校准），2~3 台 HSM + 30% 余量 |

### 11.2 高可用

- 集群 + HSM 主备（双活密钥卷 + 实时复制），同城双活，可用性 ≥ 99.99%。
- RTO < 5min、RPO = 0；异地灾备 RTO < 2h、RPO < 1min。
- 故障切换：HSM 主节点故障 < 1min 自动切换；密钥卷主副本故障 < 5min。

### 11.3 部署清单

| 组件 | 部署 | 副本 |
|------|------|------|
| crypto-service | K8s Deployment | ≥2 |
| key-service | K8s Deployment | ≥2 |
| cert-service | K8s Deployment | ≥2 |
| compliance | K8s Deployment | ≥2 |
| audit-sign-service | K8s Deployment | ≥2 |
| four-power-control | K8s Deployment | ≥2 |
| crypto-ops（前端+后端） | K8s Deployment | ≥2 |
| HSM | 硬件主备 | 2~3 |
| GoldenDB | 分布式主备 | - |
| Redis Cluster | 3 主 3 从 | - |
| MinIO + WORM | 独立 LOG 平台 | - |
| Kafka | 集群 | ≥3 |
| APISIX | 网关 | ≥2 |

### 11.4 环境与发布

- DEV / STAGING / PROD，ArgoCD 部署，金丝雀灰度（10%→50%→100%）。
- 配置经 Nacos 下发，敏感配置（HSM 连接、证书私钥路径）经 Vault（非密钥类敏感配置）。

---

## 十二、测试与验收映射

### 12.1 单测/集成测试要点（按模块）

- **crypto-service**：加解密往返、篡改验证失败、ECB 拒绝、Nonce 唯一性、信封 AAD 防篡改、白名单拒绝。
- **key-service**：状态机流转、轮换版本定位、销毁依赖检测阻断、双人复核、幂等。
- **cert-service**：签发/续期/吊销/过期提醒、CRL/OCSP、双证书协商。
- **compliance**：策略下发、白名单生效、ECB 白名单审批链。
- **audit-sign-service**：签名/整链验签（含失败告警）、证书轮换不破坏验签（AC-9.3）。
- **four-power-control**：越权 100% 拒绝、封存双人审批留痕、无物理删除（AC-9.4）。
- **DEK 缓存**：TTL 过期、Kafka 失效广播清除、内存清零、禁 swap/持久化。

### 12.2 验收标准映射

| 验收项 | 详细设计承接 | 测试类型 |
|--------|--------------|----------|
| AC-1~AC-4 | crypto-service 加解密/签名/国密/HSM 托管 | 集成/单元 |
| AC-5~AC-7 | 轮换版本定位/销毁依赖检测/双人复核 | 集成 |
| AC-8 | 审计三层防篡改 | 集成/安全 |
| AC-9 | 性能压测 + HSM 占比校准 | 性能 |
| AC-10/13 | HSM 主备故障切换 + RPO=0 | 容灾演练 |
| AC-11/12 | 证书全流程/敏感字段加密 | 集成 |
| AC-14 | CSPRNG 合规、SDK 无自生成 | 安全 |
| AC-15 | ECB 处置 | 安全 |
| AC-16 | 密钥用途隔离 | 集成/安全 |
| AC-9.3 | 审计链整链验签失败告警 | 集成/安全 |
| AC-9.4 | 越权拒绝/封存双人审批留痕 | 集成/安全 |

---

## 十三、风险与依赖

承接概要设计 §11 并细化：

| 风险/依赖 | 应对 |
|-----------|------|
| HSM 选型采购 | 提前确定供应商，验证国密兼容、DRBG 认证、主备同步能力 |
| HSM 主备同步复杂度 | 双活密钥卷 + 实时复制，故障分级，容灾演练（AC-10/13） |
| GCM Nonce 并发唯一性 | 随机+全局计数器 + HSM 防重用检测 |
| DEK 缓存安全 | 加密存储 + TTL + 事件失效 + 内存清零 + 禁 swap/持久化 |
| 各系统接入改造 | 标准 SDK + 迁移工具，分批接入 |
| 存量数据/ECB 迁移 | 轮换宽限期平滑过渡 + 白名单限期 + 禁用时间表 |
| 性能瓶颈 | 集群 + DEK 缓存 + HSM 预算 + 占比校准 + 压测 |
| 权限矩阵误配 | 授权变更双人审批，IAM 统一角色源，变更留痕 |

---

## 十四、待确认问题（研发侧新增）

| # | 问题 | 建议 | 需确认角色 |
|---|------|------|-----------|
| D1 | 各微服务容器资源配额（CPU/内存） | 按性能预算压测后核定 | 研发负责人 |
| D2 | HSM 适配层对厂商接口的抽象边界 | 已定义 `HsmGateway` SPI + MockHsmGateway（§1.3），待确认首批接入厂商与型号 | 技术负责人 |
| D3 | 审计链批量签名周期精确值（默认每日） | 按审计量评估，≤1 天 | 安全负责人 |
| D4 | DEK 缓存 TTL 精确值（默认 5min） | 在性能与安全间取平衡，可配置 | 安全负责人 |
| D5 | 信封格式版本号与 SDK 兼容策略 | 主版本向前兼容，滚动升级 | 研发负责人 |
| D6 | Redis 集群版本与 DEK 缓存禁持久化配置 | 已明确专用 DB 实例关 AOF/RDB（§11.0.3），待确认部署方案 | 技术负责人 |
| D7 | 数据库 GoldenDB 与审计检索视图的分库策略 | 审计索引与业务库隔离 | 数据负责人 |
| D8 | HSM 侧 `probeResult`（按幂等键查询在途事务结果）能力 | 纳入 HsmGateway SPI，需厂商确认是否支持（§3.5.3） | 技术负责人 |

---

> **文档状态**：v1.1 已按《CRYPTO 详细设计 研发设计评审报告》v1.0 整改高危项 H-1~H-3，待二次评审确认。
> **下一步建议**：
>
> 1. 将本详细设计 v1.1 送技术负责人与研发团队**二次评审**，重点确认 H-1（HsmGateway 适配）、H-2（DEK 缓存一致）、H-3（在途事务原子性）三项整改是否满足要求；
> 2. 二次评审通过后上传设计文档/01-CRYPTO 目录（按规范命名 `DD-INFR-01-CRYPTO-加密与密钥管理平台-v1.1.md`）；
> 3. 将各微服务拆分为研发任务（crypto-service/key-service/cert-service/...），附上本详细设计，分配给开发同学；
> 4. 将 §12 测试要点与 AC 映射拆为测试用例，分配测试同学。
