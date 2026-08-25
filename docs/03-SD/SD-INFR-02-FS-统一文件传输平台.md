# FS — 统一文件传输平台 概要设计

> 模块编号：INFR-02（FS）
> 所属层级：INFR 基础技术组件层
> 文档版本：v1.1 ｜ 编写日期：2026-08-12 ｜ 文档类型：概要设计（High-Level Design）
> 修订说明：依据《REVIEW-SD-INFR-02-FS-概要设计评审》v1.0 整改——**闭环 6 项 P1（A-1 幂等 409 SDK 解包以终态为前提 / A-2 幂等权威源与 failover 窗口 / A-3 AuditSignClient 过渡依赖 CRYPTO 签名端点契约 / A-4 审计链写放大缓解 / A-5 跨存储联合查询 / A-6 WORM 迁移与验证读取源）**，并落实 P2（MQ/StateCenter 选型、RBAC 实现位置、网关分离、D7 验收可测化显式映射）。无 P0 级阻塞
> 设计依据：《PRD-INFR-02-FS-统一文件传输平台》v1.4（及其前置评审报告 v1.3 / 复审 v1.1 / SPECIAL 架构安全专题评审 v1.0）
> 关联文档：《技术架构设计文档》v1.0（§11 外部系统对接）、《应用架构设计文档》v1.0（§5.2）、《PRD-INFR-01-CRYPTO-加密与密钥管理平台》v1.1、《SPECIAL-REVIEW-INFR-02-FS-架构安全专题评审》v1.0、《REVIEW-INFR-02-FS-需求评审报告》v1.3、《REVIEW-SD-INFR-02-FS-概要设计评审》v1.0

---

## 一、设计概述

### 1.1 设计目标

将 PRD v1.4 的需求转化为可落地的架构与模块方案，重点回答：**系统由哪些组件构成、组件如何协作、关键机制（幂等/审计/对账/RPO=0）如何在设计层闭环、依赖 CRYPTO 的能力如何衔接**。设计须满足金融级安全、可靠性（RPO=0 对账通道）、可审计（五重防篡改）、可扩展（TB 级/百路并发）四项底线。

### 1.2 设计范围（本期）

| 范围 | 内容 |
|------|------|
| 架构 | 分层架构、核心组件、部署拓扑、请求链路 |
| 模块 | F-1~F-5 五大功能域的组件级分解 |
| 机制 | 幂等去重、防篡改审计链、对账闭环、限流背压、断点续传 |
| 接口 | FS-Client SDK 契约、内部服务接口、AuditSignClient 消费契约 |
| 数据 | 逻辑模型、存储映射、审计链算法 |
| 安全 | 加密、四权分离 SoD、WORM、病毒扫描解耦 |
| 可靠性 | RPO/RTO 分层、状态中心强一致 |

### 1.3 设计原则

1. **强一致优先于性能**：对账等核心通道的关键状态（分片位点、幂等键、防重放序号）一律落状态中心，采用多数派同步复制，保证 RPO=0。
2. **异步解耦降阻塞**：病毒扫描、审计链签名、对账校验等耗时操作与传输主链路解耦，通过消息队列/独立服务承载，主链路仅做"发起 + 登记"。
3. **能力下沉 CRYPTO**：四套密钥、SM2/SM3/SM4 原语、审计签名 HSM 托管全部由 CRYPTO 提供，FS 仅持有消费契约，本地不存明文主密钥。
4. **物理/逻辑隔离**：业务库、审计库、独立审计存储、WORM 归档五类数据实体相互隔离，任一故障不影响其余完整性。
5. **接口契约标准化**：幂等返回统一 409 DUPLICATE，SDK 封装层对业务透明，避免朴素客户端误判。

### 1.4 非目标（本期不设计）

- 文件内容管理（影像/文档归档，归 ECM）——不设计内容语义层。
- 消息级异步通信（归 MQ）——FS 仅做文件级，不设计消息总线。
- 业务数据加工（归 DWMK）——不设计数据转换逻辑。
- 批量任务编排（归 SCHED）——FS 作为执行载体，对接 SCHED 回调而非自建设计调度编排。
- **多租户强隔离（DS-14）**：本期不做跨租户数据物理隔离，按机构/业务系统做配额与访问控制。

### 1.5 设计约束

- **合规**：审计与对账数据保留 ≥5 年；国密 TLS（TLCP）+ SM2/SM3/SM4 为强制算法基线。
- **金融级可用性**：核心对账通道 SLA ≥99.99%、RPO=0、RTO<5min。
- **可审计**：任何传输操作 100% 留痕且防篡改，支持合规追溯与红队验真。

---

## 二、总体架构

### 2.1 架构分层

```
┌──────────────────────────────────────────────────────────────────┐
│                          接入层 (Access Layer)                      │
│  FS-Client SDK（Java/Go/Python） │ 管理控制台 │ 外部机构适配器网关    │
└──────────────────────────────────────────────────────────────────┘
                                 │
┌──────────────────────────────────────────────────────────────────┐
│                     调度与流控层 (Scheduling & Flow)                │
│  任务调度器(Scheduler) │ 限流背压(有界队列+令牌桶+单机构配额仲裁)      │
└──────────────────────────────────────────────────────────────────┘
                                 │
┌──────────────────────────────────────────────────────────────────┐
│                       传输核心层 (Transfer Core)                    │
│  接入网关(API) │ 传输引擎(分片/断点) │ 校验 │ 压缩加密 │ 签名防重放    │
│  病毒扫描Worker(异步) │ 幂等去重(唯一索引+分布式锁)                    │
└──────────────────────────────────────────────────────────────────┘
                                 │
┌──────────────────────────────────────────────────────────────────┐
│                      业务支撑层 (Supporting Services)               │
│  对账引擎(Reconciliation) │ 审计服务(AuditService,独立账号)           │
│  AuditSignClient(审计签名消费) │ 生命周期管理(Lifecycle)              │
└──────────────────────────────────────────────────────────────────┘
         │                │                │                │
┌────────┴────────┐ ┌─────┴─────┐ ┌──────┴──────┐ ┌──────┴──────┐
│ 存储层 Storage  │ │ 状态中心   │ │ CRYPTO 集成  │ │ MON/LOG 观测 │
│ 热SSD/对象/WORM │ │ StateCenter│ │ CryptoClient │ │ 全链路traceId│
│ 独立审计存储    │ │ (强一致)   │ │ (四套密钥)   │ │              │
└─────────────────┘ └───────────┘ └─────────────┘ └─────────────┘
```

### 2.2 核心组件清单

| 组件 | 职责 | 关键依赖 |
|------|------|----------|
| **API Gateway** | 接入鉴权（IP/证书/账号）、限流背压入口、请求路由 | IAM/RBAC、StateCenter |
| **Scheduler** | 接收 SCHED 回调/定时触发，创建 TransferTask，按优先级出队 | StateCenter、CryptoClient（序号） |
| **Transfer Engine** | 分片传输、断点续传、完整性校验、压缩加密、文件签名防重放 | StateCenter、CryptoClient、Storage |
| **VirusScan Worker** | 异步隔离扫描，扫描中状态防分发，结果回写 | MQ（解耦） |
| **Idempotency Store** | 幂等键唯一索引查重、分布式锁、409 判定 | StateCenter / 业务库唯一约束 |
| **Reconciliation Engine** | 对账 Sent/Matched/Mismatch/Timeout 状态机、回执解析、升级重发 | StateCenter、PeerChannel |
| **AuditService** | 审计链构造（seqNo/prevHash/chainHash）、写入独立审计存储、定期校验 | AuditSignClient、WORM、StateCenter |
| **AuditSignClient** | 审计签名消费模块：调用 CRYPTO 签名/验签原语，封装 FS 侧契约 | CRYPTO（KMS_SM2_Sign，过渡实现） |
| **Lifecycle Manager** | 冷热分层、清理策略、保留期、合规封存（双人审批） | Storage、WORM |
| **CryptoClient** | 封装 CRYPTO 四套密钥调用（transit/at_rest/sign/audit_sign） | CRYPTO |
| **Storage Adapter** | 热 SSD、对象存储(S3 兼容)、WORM 归档的读写与分层 | 对象存储、WORM |

### 2.3 部署拓扑

- **网关分离（评审 P2-4 整改）**：**内部 API Gateway**（面向业务系统 SDK，内网，IAM 客户端证书鉴权）与**外部适配器网关**（面向 SWIFT/CIPS/银联等外部机构，独立安全边界、独立网络区、独立证书/IP 白名单）**逻辑与物理分离部署**，外部网关不暴露内部 API，仅经 Adapter 协议转换后入内部链路，避免外部攻击面波及内部通道。
- **无状态计算**：API Gateway、Scheduler、Transfer Engine、各 Worker 均为无状态，水平扩展；本地不持久化关键状态。
- **强一致状态**：StateCenter 为 5 节点集群（3 同城双 AZ + 2 第三 AZ 仲裁），多数派同步写入；与计算节点同城双 AZ 部署。
- **存储多实例**：业务库、独立审计存储、对象存储、WORM 归档分别独立实例/桶，物理与网络隔离。
- **CRYPTO 边界**：HSM/密钥托管在 CRYPTO 域内，FS 通过内网专线调用 `KMS_SM2_Sign` 等接口，私钥永不跨域。

### 2.4 端到端请求链路（上传场景）

`业务系统(SDK) → API Gateway(鉴权+限流) → Idempotency Store(查重) →[命中:409]→ VirusScan Worker(异步) → Transfer Engine(分片+校验+加密+签名) → Storage Adapter(落盘) → AuditService(链写入+签名) → 返回结果`

---

## 三、模块设计（按功能域映射）

### 3.1 F-1 传输能力 — 通道与适配器

- **内部通道**：SDK 直连 API Gateway（内部 API），由 IAM 签发客户端证书。
- **外部通道**：**逐机构适配器（Adapter）** 模式，按 `协议 × 格式 × 编码 × 加密 × 时序` 五维评估建立。
  - 通用协议：SFTP / FTPS / HTTPS / AS2（共享通用适配器骨架 + 参数化）。
  - **独立适配器**：SWIFTNet FileAct/FIN、CIPS（锁定 ISO 20022 报文类型/编码/校验/回执规范）**不归入通用协议**，独立开发，编码注意 GBK 等本地字符集。
- **PeerChannel 配置实体**承载上述五维参数（见 §6.1），支持安全隔离（独立证书/IP 白名单）。

### 3.2 F-2 传输管理 — 任务/幂等/限流

- **任务粒度**：一次调度 = 一个 `TransferTask`（批次），含多个 `FileItem`；并发计量、配额、对账均以 TransferTask 为对象。
- **限流背压**：调度入口 = 有界队列 + 令牌桶 + 单机构配额仲裁；资源耗尽向上游返回 429/503 背压信号；按优先级队列出队，防高优挤死低优。
- **幂等去重**（核心算法见 §6.3）：
  - 提交期幂等键 = `业务系统 + 业务流水号 + 文件名 + 目标路径`（**不依赖内容**，提交时确定）。
  - 归一化：业务系统/文件名做 NFC + 去空白 + 小写；业务流水号原样保留（保语义）；目标路径同口径。
  - 内容指纹（SHA-256）传输完成后附加到 TransferRecord/AuditRecord，仅作内容级防换包，不参与提交期键。
  - 接收端：**业务库 UNIQUE 索引为幂等最终权威**，`INSERT ... ON CONFLICT DO NOTHING` 为兜底判重；**StateCenter 分布式锁仅用于并发竞争收敛**（降低索引冲突重试风暴），二者以 UNIQUE 索引判定为准，锁失败可降级到索引层重试。
  - **failover 窗口一致性（评审 A-2 整改）**：StateCenter 已登记幂等键但业务库事务尚未提交即发生切换时，存在短暂"已判重未落库"窗口；因 UNIQUE 索引为最终权威，RTO<5min 切换后由新主节点重放/重新落库，索引冲突捕获保证不重复落库，仅可能短暂"漏判命中"（重复进入处理，但落库被索引拦截），不破坏不重复报送语义。
  - 幂等窗口默认 7 天（可配），过期允许重新提交。

### 3.3 F-3 安全控制 — 加密/扫描/签名

- **传输加密**：TLS 1.3 / 国密 TLCP，过程不落地明文。
- **静态加密**：落地文件 SM4 加密（DEK 由 KMS 下发，KEK 存 HSM），FS 仅持加密态 DEK。
- **压缩加密流水线**：先压缩 → 再加密 → 再传输；边传边算校验值。
- **文件签名防重放**：SM2 文件签名 + 时间戳/单调序号（序号由 StateCenter 持久化生成，切换不回退）。
- **病毒扫描**：隔离暂存 → 异步扫描 → 入库；扫描中（Scanning）状态禁止分发；隔离（Quarantined）状态阻断任何分发；扫描吞吐 ≥2GB/min（独立集群）。

### 3.4 F-4 文件管理 — 审计/对账/密钥

- **F-4.2 防篡改审计（五重组合）**：
  1. 哈希链（骨）：`chainHash = SM3(prevHash‖recordHash‖seqNo‖eventTime)`，逐条串联。
  2. 审计 SM2 签名（锁）：链尾 `chainHash` 经 AuditSignClient 调用 CRYPTO `KMS_SM2_Sign` 签名，私钥 HSM 托管。
  3. 独立审计存储（壳）：独立服务账号，仅 INSERT/APPEND。
  4. WORM 归档（仓）：保留锁至 `retentionUntil`（≥5 年），期内不可改/删。
  5. 定期对账校验（眼）：每日全量 + 每批次增量重建链并验签，断链/验签失败 → P1 告警 + 工单，校验任务自身写审计。
- **F-4.3 对账闭环**：Sent/Matched/Mismatch/Timeout 状态机；回执超时默认 120min（可配）；匹配键 = 批次号 + 文件标识 + 业务流水号；Mismatch/Timeout 升级人工 + 重发（保留原序号防重放）。
- **F-4.4 四套密钥**：传输 / 静态 / 文件签名 / 审计签名，全部 CRYPTO 承接，FS 经 CryptoClient 调用，双人复核。

### 3.5 F-5 数据与接口

- 六大数据对象（TransferTask/FileItem/ChunkRecord/TransferRecord/AuditRecord/PeerChannel）见 §6。
- SDK 接口契约（upload/download/query/cancel/retry）见 §5.1。
- 任务级/分片级/对账级三套状态机见 §6.2。

---

## 四、核心流程设计（时序）

### 4.1 上传/下发主流程

```
业务系统(SDK)          API Gateway        Idempotency        VirusScan        Transfer Engine      Storage       AuditService
    │ 上传(幂等键)          │                  │                  │                  │              │              │
    │─────────────────────→│ 鉴权+限流背压     │                  │                  │              │              │
    │                      │─────────────────→│ 查唯一索引       │                  │              │              │
    │                      │                  │ 命中?            │                  │              │              │
    │  409 DUPLICATE ◀─────│◀─────────────────│ (是,带原recordId) │                  │              │              │
    │                      │                  │ (否)            │                  │              │              │
    │                      │ 隔离暂存 ────────→│                  │ 异步扫描         │              │              │
    │                      │                  │                  │─→ Scanning 禁分发│              │              │
    │                      │─────────────────────────────────────────────────────→│ 分片+校验+加密+签名│
    │                      │                  │                  │                  │─→ 落盘(密文)  │
    │                      │                  │                  │                  │              │              │
    │                      │                  │                  │                  │ 链写入+SM2签名│
    │ 结果+审计摘要 ◀────────────────────────────────────────────────────────────│──────────────│
```

### 4.2 批量与调度流程

```
SCHED(cron/事件) → Scheduler 创建 TransferTask(优先级, 多 FileItem)
  → 限流/配额仲裁 → 按优先级分批 → 逐 FileItem 独立校验/成功判定
  → 批次汇总报告 → 失败文件退避重试(默认3次) → 仍失败入失败队列+告警
  → 全量审计入库(哈希链, 含幂等键)
```

### 4.3 对账收发闭环流程

```
定时触发 → 生成/发送对账文件(签名+序号) → Sent
  → 等待回执(超时阈值 120min)
  → 匹配键比对 ──┬─ 匹配 → Matched
                 ├─ 不匹配 → Mismatch(升级+人工→可回迁Resent)
                 └─ 超时 → Timeout(升级+重发/人工)
  → 闭环入库 + 审计(匹配键/超时阈值/回执详情)
```

### 4.4 幂等命中（409）流程

```
并发请求 R1/R2 同幂等键到达 → Idempotency Store 唯一索引竞争
  → R1 抢先 INSERT 成功 → 正常处理 → 返回 200 + recordId（PROCESSING 起）
  → R2 冲突捕获(ON CONFLICT) → 查原记录 → 返回 409 DUPLICATE{ existingRecordId, status, result }
  → SDK 解包规则（关键，见下）：
       · status=SUCCESS/FAILED（终态）→ SDK 默认吞 409 解包 result，对业务透明
       · status=PROCESSING（进行中）→ SDK **不得**解包为成功，须按原 recordId 轮询至终态
```

> **幂等解包正确性边界（评审 A-1 整改）**：409 仅代表"同键请求已由 R1 占用"，不代表"R1 已成功"。SDK 解包为业务成功**必须以原请求达到终态为前提**；对 `status=PROCESSING` 的 409 若误解包为成功，会导致业务静默误判、掩盖 R1 最终失败。**验收补充（PRD AC-13 增加子项 AC-13.6）**：构造"首次仍在 PROCESSING 的并发重复"场景——R2 收到 409+PROCESSING，SDK 不应返回成功，须轮询至 R1 终态后返回该终态结果；R1 最终失败时 R2 得到 FAILED，不出现"重复成功"。

---

## 五、接口设计

### 5.1 FS-Client SDK 接口契约

```java
TransferTask upload(String taskId, String idempotencyKey, String filePath, UploadOptions options);
TransferTask download(String taskId, String idempotencyKey, String filePath, DownloadOptions options);
TransferTask queryTask(String taskId);
void cancelTask(String taskId);          // 保留已传分片
TransferTask retryTask(String taskId);   // 沿用原幂等键
```

`UploadOptions/DownloadOptions`：分片大小、压缩/加密标记、优先级、deadline、回调（progress/complete/fail，支持同步轮询 + 异步 Webhook）、幂等窗口（默认 7 天）、失败重试策略。

### 5.2 内部服务接口（REST/RPC，示意）

| 接口 | 方向 | 说明 |
|------|------|------|
| `POST /api/v1/task` | SDK→Gateway | 创建传输任务（带幂等键） |
| `POST /internal/audit/append` | AuditService 内部 | 追加审计记录（含 chainHash、signature） |
| `POST /internal/recon/notify` | 外部适配器→Reconciliation | 回执通知 |
| `GET /internal/state/{key}` | 各组件→StateCenter | 读取幂等键/分片位点/序号 |

### 5.3 AuditSignClient 消费契约（FS 侧）

```java
// 审计链签名：chainHash → 签名值 + 证书标识 + 密钥版本
SignResult sign(byte[] chainHash);
// 验签：校验签名 + 证书 + chainHash 一致性
boolean verify(byte[] signature, byte[] chainHash, String signerCertId);
```

- FS 负责审计链构造、seqNo/prevHash/chainHash 计算、验签编排与对账校验。
- CRYPTO 负责私钥托管与签名原语（`KMS_SM2_Sign`）。
- **过渡实现**：CRYPTO v1.3 立项前，基于 CRYPTO 现有 HSM/密钥能力 + FS AuditSignClient 模块实现，列为跨模块依赖 **#FS-AUDIT-SIGN**。
- **CRYPTO 签名端点契约（评审 A-3 整改，#FS-AUDIT-SIGN 接口交付项）**：过渡实现的落地前提是 CRYPTO 侧必须暴露可供 FS 调用的签名端点，契约如下：
  - 端点：`POST /kms/v1/sm2/sign`（对齐 CRYPTO `KMS_SM2_Sign` 规划）；入参 `message_hash`（chainHash 的 SM3 摘要）、`key_id`（审计签名密钥逻辑 ID）、`key_version`（可空，默认 Active）；出参 `signature`（Base64）、`signer_cert_id`、`key_version`、`audit_ref`（本次签名操作防篡改审计引用）。
  - 错误码：`KEY_NOT_FOUND`（密钥未就绪）、`HSM_BUSY`（HSM 过载，FS 侧退避重试）、`INVALID_KEY_STATE`（密钥非 Active，如已吊销）。
  - **接口真空风险**：若 CRYPTO v1.1 未文档化该端点，过渡实现无法独立启动；故将"CRYPTO 提供审计签名端点"列为 #FS-AUDIT-SIGN 的**接口交付项**，需在评审会与 CRYPTO 负责人确认端点可用性与排期，否则审计链签名（D2）临时降级为"链写入 + 待签名补齐"模式（见 §8.2 写放大缓解）。

### 5.4 409 DUPLICATE 响应契约

```json
{
  "code": "DUPLICATE",
  "httpStatus": 409,
  "idempotencyKey": "a1b2c3...",
  "existingRecordId": "rec-20260812-0001",
  "status": "SUCCESS",
  "result": { "fileName": "recon_20260812.dat", "size": 1048576, "checksum": "sm3:9f86d0...", "completedAt": "2026-08-12T09:31:02+08:00" },
  "message": "重复提交，已返回首次处理结果"
}
```

---

## 六、数据模型设计

### 6.1 逻辑模型（核心字段）

| 对象 | 关键字段 | 存储实体 |
|------|----------|----------|
| **TransferTask** | taskId(PK)、idempotencyKey(UNIQUE)、bizSystem、priority、src/dst、channelId、scheduleType、retryPolicy、deadline、status、createTime | 业务库 |
| **FileItem** | fileId(PK)、taskId(FK)、fileName、size、chunkCount、chunkSize、sha256/sm3、signature、chunkStorageRef、status | 业务库 |
| **ChunkRecord** | chunkId(PK)、fileId(FK)、chunkNo、chunkFingerprint、chunkStorageRef、progress、retryCount、status | 业务库/对象 |
| **TransferRecord** | recordId(PK)、taskId、fileId、idempotencyKey、direction、channelId、start/endTime、result、checksum | 业务库 |
| **AuditRecord** | auditId(PK)、seqNo(单调递增)、recordId、idempotencyKey、checksum、operator、opType、file、channel、time、result、prevHash、chainHash、signature、signerCertId、merkleIndex、storeLocation、retentionUntil | 独立审计存储 |
| **PeerChannel** | channelId(PK)、orgName、protocolType、protocolVariant、host/port、cert、ipWhitelist、encoding、signPolicy、timingPolicy、status | 业务库 |

### 6.2 状态机（三套）

- **任务级**：`Pending → Transferring → Verifying → Success`；失败路径 `Retrying → Failed(人工重跑→Pending)`；`Cancelled(保留分片→恢复→Pending)`；Transferring 允许 Partial 中间态（FileItem 级）。
- **分片级**：`Pending → Transferring → Verifying → Success`；双超时阈值（分片 30min / 文件 4h）。
- **对账级**：`Sent → Matched / Mismatch / Timeout`；Mismatch/Timeout 升级告警，可回迁 Resent（保留原序号）。

### 6.3 审计链算法（防篡改核心）

```
recordHash   = SM3( canonical(规范化字段) )
chainHash    = SM3( prevHash ‖ recordHash ‖ seqNo ‖ eventTime )
signature    = SM2-Sign( chainHash, 审计专用私钥 @HSM via AuditSignClient )
MerkleRoot   = 周期性(每批/每小时)对 chainHash 集合构建 Merkle 根 → 锚定外部可信存储
```

- 任何历史字段改动 → 该记录及其后所有 chainHash 重算不一致 → 断链。
- "重写整链"伪造在验签环节失败（私钥在 HSM 不可得）。
- 定期对账校验：重建链 + 验签 + Merkle 根比对；失败 → P1 告警 + 工单 + 定位 seqNo 区间。

### 6.4 审计链写放大缓解（评审 A-4 整改，对齐 PRD #13）

每笔审计记录一次 HSM SM2 签名，千万级/日审计量下 HSM 吞吐可能反压主链路。设计采用**三级缓解**，逐级兜底：

1. **Merkle 批签名（主方案）**：审计记录先只计算 `chainHash` 并落链（DB_LIVE，无 HSM 调用）；以 `merkleIndex` 分批（如每批 1000 条），对批内 `chainHash` 集合构建 Merkle 根，**仅对 Merkle 根做一次 SM2 签名**（而非逐条签名），签名值挂批首记录，`signerCertId`/`keyVersion` 随批登记。验签时先校验 Merkle 根签名，再校验单条 `chainHash` 属该批 Merkle 树。HSM 签名次数由"每记录 1 次"降至"每批 1 次"，吞吐提升约批大小倍。
2. **异步签名队列（兜底）**：签名动作与审计写入解耦——审计先以"未签名"状态落链（`signature` 空、状态 `PENDING_SIGN`），经异步签名队列批量补签；**补齐前该批不通过对账校验**（对齐 REQ-U12/AC-9.3），但不阻塞传输主链路。
3. **HSM TPS 预算与压测**：单 HSM 实例 SM2 签名基准 ≥ 2000 TPS（需压测确认），按批签名后审计链 HSM 占用 ≪ 传输主链路；设计给出**签名缓冲水位**（队列积压阈值，超阈值降级为"链写入+延迟补签"并告警）。压测验证项纳入 AC-10 容量基线。

> 接口真空降级（见 §5.3）：若 CRYPTO 签名端点不可用，临时启用"链写入 + 待签名补齐"模式（仅 Merkle 根待补），不阻断传输，待端点就绪后补签并恢复完整验签。

---

## 七、存储与中间件设计

| 存储/中间件 | 选型 | 用途 | 隔离要求 |
|-------------|------|------|----------|
| **StateCenter** | 强一致 KV 集群（ETCD 等价物，Raft/Paxos，**5 节点（部署规格：3 节点同城双 AZ + 2 节点第三 AZ 仲裁）**，SSD 持久化，磁盘预估：幂等键/分片位点/序号均为小 KV，日增量 < 50GB，保留 30 天滚动） | 幂等键、分片位点、防重放序号 | 多数派同步写、同城双 AZ + 仲裁节点防脑裂 |
| **业务库** | 关系型（主从 + 分库） | TransferTask/FileItem/ChunkRecord/TransferRecord/PeerChannel | 独立实例 |
| **独立审计存储** | 独立实例/桶（独立服务账号，仅 INSERT/APPEND） | AuditRecord 实时链（DB_LIVE） | 与业务库、WORM 物理/逻辑隔离 |
| **对象存储** | S3 兼容（版本 + 加密） | 热/冷文件、大文件流式 | 读写分离 |
| **WORM 归档** | 合规对象存储（对象锁） | 审计 ≥5 年归档（WORM_ARCHIVE） | 保留期不可改/删 |
| **消息队列** | **Kafka（选定，3 副本 + 分区按 taskId 哈希）**，用于病毒扫描、审计异步签名、对账事件解耦；topic 隔离（scan/audit-sign/recon），保留 7 天，积压告警阈值按分区 Lag 配置 | 削峰填谷、异步解耦 | 独立集群，与普通业务消息隔离 |

- **TB 级大文件**：直接流式对接对象存储，避免双写；分片可调（4MB~64MB，默认 8MB）。
- **冷热分层**：在途/近期存 SSD，归档/对账存对象存储，≥5 年进 WORM。

---

## 八、安全设计

### 8.1 加密与签名

- 传输：TLS 1.3 / TLCP；存储：SM4（DEK 加密态存 FS，KEK 存 HSM）。
- 文件签名：SM2（HSM 保护私钥）+ 时间戳/单调序号防重放。
- 审计签名：SM2（HSM 托管，经 AuditSignClient），SM3+SM2 国密基线，跨境并行 SHA-256+ECDSA。

### 8.2 审计防篡改五重组合

哈希链（骨）+ 审计 SM2 签名（锁）+ 独立审计存储（壳）+ WORM 归档（仓）+ 定期对账校验（眼）——任一缺失即降级，设计上五者联动。

> **跨存储联合查询路径（评审 A-5 整改）**：`AuditRecord` 存于独立审计存储、`TransferRecord` 存于业务库，二者物理隔离。合规追溯/对账需"按幂等键/recordId 联合查询"时，**禁止跨库 JOIN**，统一由应用层（AuditService/对账引擎）以 `recordId`/`idempotencyKey` 为关联键两次查询后组装；查询一律经**审计查询岗只读凭证**（非写入账号），独立审计存储对查询岗仅开放 SELECT；幂等键、recordId 在两类存储中均建索引，保证关联查询性能。此约束同时支撑 §8.3 四权分离（查询与写入分置）。

> **WORM 迁移触发与验证读取源（评审 A-6 整改）**：审计数据生命周期 `DB_LIVE（实时链） → WORM_ARCHIVE（合规归档）`。迁移触发：**按时间窗口**（如实时链保留 90 天后迁移）或**按量阈值**自动触发，由 Lifecycle Manager 调度；迁移以 `seqNo` 区间批量为单位，**幂等迁移**（以 `seqNo` 去重键，失败可重跑不重复），迁移完成置 `storeLocation=WORM_ARCHIVE`。**验证读取源**：对账校验/追溯优先读取 `WORM_ARCHIVE`（合规口径），`DB_LIVE` 仅作近期热链；迁移未完成区间读 `DB_LIVE` 并标记"待归档"。保留期（`retentionUntil`，≥5 年）内 WORM 对象锁生效，验证时对改动/删除操作由存储层拒绝（对齐 AC-9.5）。

### 8.3 四权分离 SoD

- 通用矩阵：发起/通道/安全策略/审计导出审批/密钥管理/生命周期清理 由不同角色担任，关键四类互斥。
- 审计专用矩阵：写入/查询/导出/删除四权分置独立角色；合规封存须第二人审批且动作写审计；任何角色默认无 delete，仅逻辑封禁。
- **RBAC SoD 冲突检测（实现位置，评审 P2-3 整改）**：角色-权限模型与冲突检测由 **IAM 统一提供**（FS 不自建权限引擎），FS 仅消费 IAM 下发的角色与令牌；当用户/角色分配触发 SoD 冲突时，由 IAM 在分配环节拒绝并提示冲突原因，FS 侧在配置管理界面透传该拒绝。审计四权矩阵（写入/查询/导出/删除）与通用矩阵均在 IAM 中以角色定义，FS 各组件调用前经 IAM 鉴权。

### 8.4 病毒扫描解耦

隔离暂存 → 异步扫描 → 入库；Scanning 状态禁分发，Quarantined 状态阻断；扫描吞吐 ≥2GB/min 独立集群，不阻塞主链路。

---

## 九、高可用与容灾设计

| 通道 | RPO | RTO | 实现 |
|------|-----|-----|------|
| 核心对账通道 | **0** | <5min | StateCenter 强一致 + 多数派同步复制 + 仲裁防脑裂；备节点心跳接管；切换后状态不回退 |
| 普通通道 | <1min | <30min | 异步复制 + 本地持久化 |

- 关键状态（分片位点、幂等键、防重放序号）全部 StateCenter 持久化，任何节点接管后读一致状态续传，不依赖故障节点本地缓存。
- 无状态计算节点可随意重启/扩容，故障自愈。

---

## 十、性能与容量设计（映射 PRD §7.2b）

| 项 | 常态 | 峰值/例外 | 容量目标 |
|----|------|-----------|----------|
| 单文件上限 | 10GB | TB 级例外（≥2GB/min 单文件吞吐） | 特殊分片/校验/扫描策略 |
| 单路吞吐 | ≥200MB/min | ≥400MB/min | 单路基线 |
| 并发任务 | ≥100 | ≥300 | 计量对象=任务 |
| 日终总量 | ≤5TB/<4h | — | 所需聚合吞吐 ≥22GB/min（≈355MB/s） |
| 出口带宽 | ≥500MB/s（冗余~40%） | — | 集群上下行合计 |
| 存储 I/O | ≥400MB/s（读写分离） | — | 热 SSD 集群 |
| 扫描吞吐 | ≥2GB/min | — | 独立扫描集群 |
| 加解密吞吐 | ≥2GB/min/节点 | 多节点扩展 | 对接 CRYPTO |

**容量约束**：单路 200MB/min ≠ 系统容量；日终 5TB/4h 依赖并发路数 × 单路吞吐 × 带宽三要素协同。不足时显式降级（延时限/缩总量），不得以单路吞吐冒充系统容量。TB 级例外不占日终预算主力。

---

## 十一、关键设计决策（ADR 摘要）

| 编号 | 决策 | 结论 | 权衡 |
|------|------|------|------|
| ADR-1 | 幂等命中返回码 | **409 DUPLICATE**（非 200）；**SDK 仅对终态（SUCCESS/FAILED）解包为成功，PROCESSING 须轮询**（评审 A-1 整改） | 标准 REST 语义 + SDK 透明解包，消除朴素客户端误判；待 #11 终裁 |
| ADR-2 | 幂等键是否含内容指纹 | **不含**；指纹传输后附加防换包 | 解决 TB 级"传输前无指纹"矛盾，兼顾 SPECIAL 防换包意图 |
| ADR-3 | 防篡改机制 | **哈希链 + 审计 SM2 签名**（Merkle 批签名缓解写放大，评审 A-4 整改） | 仅哈希链防不住"重写整链"，签名锁死连续性 |
| ADR-4 | 状态中心选型 | 强一致 KV（ETCD 等价物，5 节点 + 仲裁） | 满足 RPO=0 与序号强一致，非各节点本地状态 |
| ADR-5 | 审计签名承接 | **CRYPTO HSM 能力 + FS AuditSignClient 消费**（过渡）；依赖 CRYPTO 暴露 `KMS_SM2_Sign` 端点（#FS-AUDIT-SIGN 接口交付，评审 A-3 整改） | 不阻塞 FS 研发，待 CRYPTO v1.3 立项正式承接 |
| ADR-6 | 存储隔离 | 业务库/独立审计存储/WORM 三者物理逻辑隔离 | 任一故障不影响其余完整性 |
| ADR-7 | 幂等权威源（评审 A-2 整改） | **业务库 UNIQUE 索引为最终权威**，StateCenter 分布式锁仅收敛并发；failover 窗口以索引兜底，仅可能短暂漏判命中、不破坏不重复报送 | 以最简单可靠的索引层保证不重复落库 |

> **D7 验收可测化 CI 门禁映射（评审 P2-5 整改）**：SPECIAL 基线 D7 要求验收可测化并纳 CI 门禁，本设计显式映射如下——AC-9.1~9.5（审计防篡改）与 AC-13.1~13.6（幂等，含新增 13.6 并发命中 PROCESSING）在 CI 中作为 Release 门禁，任一失败阻断发布；性能 AC-10（含 §6.4 签名缓冲水位压测）、高可用 AC-11（RPO=0 故障切换）、对账 AC-12 均纳入回归套件。设计阶段即明确"不可测 = 不可发布"，避免验收后置。

---

## 十二、依赖与风险

| 依赖/风险 | 说明 | 应对 |
|-----------|------|------|
| CRYPTO 审计签名能力（#FS-AUDIT-SIGN） | FS 审计签名依赖 CRYPTO，当前为过渡实现 | 立项推进 CRYPTO v1.3 规划 F-5；过渡实现不阻塞研发 |
| 外部机构适配复杂度 | SWIFT/CIPS 协议特殊 | 独立适配器 + 五维评估；报文体系/编码/回执锁定 |
| 审计链写放大 | 哈希+SM2 签名写放大对单路吞吐影响 | 设计给出基准 + 压测验证（#13） |
| 单机构配额绕过 | 高优插队挤死低优 | 有界队列 + 令牌桶 + 配额仲裁 + 背压 |
| WORM 检索性能 | ≥5 年归档检索延迟与容量 | 冷热迁移 + 容量规划（#14） |
| RPO=0 强一致 | 脑裂导致状态分叉 | 多数派同步复制 + 仲裁选主 |

---

## 十三、待确认问题（承 PRD，带入设计评审）

| # | 问题 | 影响设计的点 | 需确认角色 |
|---|------|--------------|-----------|
| 11 | 409 DUPLICATE 契约终裁（ADR-1） | SDK 错误码/重试/告警口径；v1.1 已明确"仅终态解包"（A-1），待评审终审裁 | 技术负责人 |
| 12 | 审计签名密钥轮换/机构国密互认（#FS-AUDIT-SIGN） | AuditSignClient 过渡边界、CRYPTO F-5 立项 | 安全/CRYPTO 负责人 |
| 13 | 审计链写放大（ADR-3） | v1.1 已给 Merkle 批签名 + 异步签名队列缓解（§6.4），待压测确认 HSM TPS 基准 | 架构/研发 |
| 14 | WORM 检索性能与容量规划 | v1.1 已补迁移触发 + 验证读取源（§8.2），待归档选型与容量规划 | 研发/合规 |
| 15 | 病毒扫描引擎选型与集群容量（≥2GB/min） | VirusScan Worker 部署规格 | 技术负责人 |
| 16 | SWIFT/CIPS 接入资源与排期 | 独立适配器开发量/排期 | 技术负责人 |
| 17 | **CRYPTO 审计签名端点可用性（A-3 新增）** | 过渡实现落地前提；需 CRYPTO 在 v1.1 暴露 `KMS_SM2_Sign` 端点（#FS-AUDIT-SIGN 接口交付项），否则启用"链写入+待补签"降级模式 | 安全/CRYPTO 负责人 |

---

> **文档状态**：FS 概要设计 v1.1 已按《REVIEW-SD-INFR-02-FS-概要设计评审》v1.0 **闭环 6 项 P1（A-1~A-6）并落实 5 项 P2（A-7/A-8 相关）**——幂等 409 终态解包（§4.4/ADR-1）、幂等权威源与 failover（§3.2/ADR-7）、AuditSignClient CRYPTO 端点契约（§5.3）、审计链写放大缓解（§6.4）、跨存储联合查询（§8.2）、WORM 迁移与验证（§8.2）、MQ/StateCenter 选型与规格（§7）、RBAC 实现位置（§8.3）、网关分离（§2.3）、D7 验收可测化 CI 映射（§11）。评审结论为"有条件通过"，整改后可作为研发详细设计输入。
> **下一步**：请技术架构 + 系统设计 + 安全架构师基于 v1.1 复评；建议评审会现场裁定 A-1（409 终裁）、A-3（CRYPTO 签名端点）、A-4（写放大压测）；将 A-1~A-6 拆为事项指派负责人，A-3 关联 #FS-AUDIT-SIGN 跨模块依赖。
