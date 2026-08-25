# FS — 统一文件传输平台 详细设计

> 模块编号：INFR-02（FS）
> 所属层级：INFR 基础技术组件层
> 文档版本：v1.0 ｜ 编写日期：2026-08-13 ｜ 文档类型：详细设计（Detailed Design）
> 设计依据：《PRD-INFR-02-FS-统一文件传输平台》v1.4、《SD-INFR-02-FS-统一文件传输平台-概要设计》v1.1（及其评审报告 v1.0）
> 关联文档：《REVIEW-INFR-02-FS-需求评审报告》v1.3、《SPECIAL-REVIEW-INFR-02-FS-架构安全专题评审》v1.0、《PRD-INFR-01-CRYPTO-加密与密钥管理平台》v1.1、《REVIEW-SD-INFR-02-FS-概要设计评审》v1.0

---

## 一、详设范围与承接说明

本详细设计在《SD-INFR-02-FS-概要设计》v1.1 基础上**向下钻取**，将架构/模块/机制层面决策落地为研发可直接实现的接口 schema、建表 DDL、算法伪代码、状态机转移表、错误码、配置项与部署清单。概要设计 v1.1 已闭环评审 A-1~A-8，本详设**继承全部整改结论**并深化：

| 概要设计结论 | 详设深化点 |
|--------------|------------|
| ADR-1 幂等 409 仅终态解包（A-1） | §3.1 错误码表 + §4.2 幂等判定伪代码 + §4.1 SDK 轮询实现 |
| ADR-7 幂等权威源 UNIQUE 索引（A-2） | §4.2 DDL `uk_idem_key` + failover 处理流程 |
| ADR-5 / #FS-AUDIT-SIGN 端点契约（A-3） | §3.4 FS→CRYPTO `KMS_SM2_Sign` 完整参数与降级模式 |
| §6.4 Merkle 批签名（A-4） | §4.3 批签名 + 异步签名队列伪代码 + HSM TPS 预算 |
| §8.2 跨存储联合查询（A-5） | §5.2 查询岗只读视图 + 应用层组装实现 |
| §8.2 WORM 迁移（A-6） | §6.3 迁移调度伪代码 + 验证读取源 |
| §7 MQ/StateCenter 选型（A-7） | §7 部署清单含 Kafka 分区/StateCenter 规格 |
| §11 D7 验收可测化（A-8） | §10 错误码与 §9 压测方案纳入 CI 门禁映射 |

---

## 二、对外 REST API 完整定义

基础路径：`/api/v1`，鉴权：IAM 客户端证书（mTLS）+ 角色令牌。所有响应统一封装：

```json
{ "code": "OK|DUPLICATE|...", "message": "...", "data": {...}, "traceId": "..." }
```

| # | 方法 | 路径 | 说明 | 关键请求体 | 关键响应 / 状态码 |
|---|------|------|------|-----------|-------------------|
| 1 | POST | `/task` | 创建传输任务（带幂等键） | `idempotencyKey, bizSystem, fileName, filePath, channelId, priority, options` | `taskId, recordId, status`（200）；重复命中 409 DUPLICATE（见 §4.2） |
| 2 | GET | `/task/{taskId}` | 查询任务状态 | — | 任务级状态机（§4.1）+ FileItem 进度 |
| 3 | POST | `/task/{taskId}/cancel` | 取消任务（保留已传分片） | `reason` | 200；校验 Cancelled 合法转移 |
| 4 | POST | `/task/{taskId}/retry` | 沿用原幂等键重试 | `retryPolicy`（可选覆盖） | 新建/复用 TransferTask，status=Pending |
| 5 | POST | `/file/chunk` | 分片上传（断点续传） | `taskId, fileId, chunkNo, chunkFingerprint, bytes` | 200 + 分片落点；双超时阈值判定 |
| 6 | GET | `/file/chunk/next?taskId=&fileId=` | 查询下一个待传/断点分片 | — | `nextChunkNo, totalChunks` |
| 7 | POST | `/audit/verify` | 触发指定 seqNo 区间审计链校验 | `seqFrom, seqTo` | 校验结果 JSON（链连续 + 签名 + Merkle 根） |
| 8 | GET | `/recon/{batchNo}` | 查询对账状态 | — | Sent/Matched/Mismatch/Timeout |
| 9 | POST | `/internal/recon/notify` | 外部适配器回执通知（内部） | `batchNo, receiptHash, status` | 200，驱动对账状态机（§4.5） |

> **幂等键 generation 契约**：客户端**必须**携带 `idempotencyKey`（由 SDK 按归一化规则生成，见 §4.2）；服务侧以 UNIQUE 索引为最终权威，缺失键则拒收（400 MISSING_IDEM_KEY）。

---

## 三、SDK 详细封装

### 3.1 上传主流程（含幂等/重试/轮询）

```java
public TransferResult upload(UploadRequest req) {
    String idemKey = Idempotency.normalize(req);          // §4.2 归一化
    // 1) 创建任务（带幂等键）
    ApiResp resp = gateway.post("/task", req.withIdemKey(idemKey));
    if (resp.isDuplicate()) {                             // HTTP 409
        DupHit dup = resp.as(DupHit.class);
        if (dup.status.isTerminal())                      // SUCCESS/FAILED（A-1）
            return dup.toResult();                        // 透明返回首次结果
        // PROCESSING：不得解包为成功，轮询至终态（A-1）
        return pollUntilTerminal(dup.existingRecordId, req.options.timeout);
    }
    // 2) 分片上传（断点续传）
    TransferTask task = resp.as(TransferTask.class);
    for (Chunk c : planChunks(req)) {
        retryWithBackoff(() -> chunkUpload(task, c), req.options.retryPolicy);
    }
    // 3) 进度回调（同步轮询或异步 Webhook）
    return waitComplete(task.taskId, req.options);
}
```

- **重试退避**（默认）：指数退避 1s→2s→4s→…→30s（封顶），最多 3 次；网络 5xx/超时触发；409 DUPLICATE 不重试（按 §4.2 处理）。
- **进度回调**：`options.callback` 支持 `(Progress)` 轮询回调与 `Webhook{progressUrl, completeUrl, failUrl}` 异步推送二选一；Webhook 超时重推 3 次。
- **轮询终态**：`pollUntilTerminal` 以 `interval=2s, maxWait=options.timeout(默认 30min)` 轮询 `/task/{id}`，命中终态返回；超时抛 `TimeoutException`（不静默成功）。

### 3.2 FS→CRYPTO 调用契约（四套密钥 + 审计签名）

| 能力 | 端点（规划） | 入参 | 出参 | 错误码 |
|------|-------------|------|------|--------|
| 传输/静态加密 | `POST /kms/v1/transit/encrypt` | `plaintext, key_id, key_version` | `ciphertext, dek_ref` | KEY_NOT_FOUND |
| 解密 | `POST /kms/v1/transit/decrypt` | `ciphertext, dek_ref` | `plaintext` | INVALID_DEK |
| 文件签名 | `POST /kms/v1/sm2/sign` | `message_hash, key_id(sign), sign_algorithm` | `signature, cert_sn` | HSM_BUSY |
| **审计签名（A-3）** | `POST /kms/v1/sm2/sign` | `message_hash(=SM3(chainHash)), key_id(audit_sign), key_version` | `signature, signer_cert_id, key_version, audit_ref` | KEY_NOT_FOUND / HSM_BUSY / INVALID_KEY_STATE |

> **接口真空降级（A-3）**：若 CRYPTO v1.1 尚未暴露审计签名端点，AuditService 启用"链写入 + 待补签"模式——`AuditRecord.signature` 置空、`signState=PENDING_SIGN`，入异步签名队列（§4.3）；待端点就绪后批量补签并恢复完整验签。该降级不影响传输主链路，但补齐前该批不通过对账校验（对齐 REQ-U12/AC-9.3）。

---

## 四、核心机制详细设计

### 4.1 分片传输与断点续传状态机

**任务级状态机（详化 SD §6.2）**

```
Pending ──创建──→ Transferring ──全部分片成功──→ Verifying ──校验通过──→ Success
   │                 │  │                            │
   │                 │  └──某分片失败(≤重试)──→ Retrying ──成功──→ Transferring
   │                 │                              └──超重试──→ Failed ──人工重跑──→ Pending
   └──cancel──→ Cancelled(保留分片) ──恢复──→ Pending
```

**分片级状态机**：`Pending → Transferring → Verifying → Success`；双超时：`CHUNK_TIMEOUT=30min`（单分片）、`FILE_TIMEOUT=4h`（单文件）；超时触发 `Retrying`，超重试转 `Failed`。

**断点续传算法**：

```
planChunks(file):  size=file.size; n=ceil(size/CHUNK_DEFAULT(8MB)); return [0..n)
onResume(taskId,fileId):
    done = StateCenter.get("chunk:done:"+fileId)             // 已成功分片号集合
    return chunks.filter(c -> !done.contains(c.no))          // 仅传缺失分片
onChunkSuccess(taskId,fileId,no):
    StateCenter.append("chunk:done:"+fileId, no)             // 强一致位点，切换续传
```

### 4.2 幂等去重详细实现（ADR-1/ADR-2/ADR-7）

**归一化函数**（PRD D4 / SD §3.2）：

```
normalize(req):
    biz   = NFC(req.bizSystem).strip().toLowerCase()
    fname = NFC(req.fileName).strip().toLowerCase()
    sn    = req.bizSerialNo                              // 原样保留（保语义，区分大小写）
    path  = NFC(req.targetPath).strip().toLowerCase()
    return join("|", biz, sn, fname, path)               // 提交期幂等键（不含内容指纹）
```

**判定流程（UNIQUE 索引为最终权威，A-2）**：

```
1. 计算 idemKey = normalize(req)
2. try:
     INSERT INTO transfer_record(record_id, idempotency_key,...) VALUES(...,idemKey,...)
   catch UniqueViolation:                                  // 索引层最终裁决
     existing = SELECT * FROM transfer_record WHERE idempotency_key=idemKey
     return 409 DUPLICATE{existingRecordId, status, result}
3. 正常处理，state=PROCESSING
```

- **failover 窗口（A-2）**：StateCenter 锁仅收敛并发竞争（降低索引冲突重试风暴），锁失败可降级到索引层重试；若 StateCenter 已登记但业务库事务未提交即切换，因 UNIQUE 索引为最终权威，新主重放落库时索引冲突捕获保证不重复落库，仅可能短暂"漏判命中"（重复进入处理但落库被拦截），不破坏不重复报送语义。

### 4.3 审计哈希链 + Merkle 批签名（§6.3/§6.4，A-4）

**单条记录计算**：

```
recordHash = SM3( canonical(operator, opType, file, channel, time, result, checksum) )
chainHash  = SM3( prevHash ‖ recordHash ‖ seqNo ‖ eventTime )
// 写入 DB_LIVE：signature 暂空、signState=PENDING_SIGN（异步补签兜底）
```

**Merkle 批签名（主方案，每批 BATCH=1000 条）**：

```
batch = AuditRecord[seqNo in [k*BATCH, (k+1)*BATCH)]
merkleRoot = buildMerkle(batch.map(r -> r.chainHash))
sig = CryptoClient.auditSign(SM3(merkleRoot))          // 每批仅 1 次 HSM SM2 签名
UPDATE audit_record SET signature=sig, signer_cert_id, key_version, merkle_index=k
       WHERE seqNo IN batch
```

**异步签名队列（兜底）**：`audit-sign` topic（Kafka，§7）消费 PENDING_SIGN 记录，批量调用 CRYPTO 补签；队列积压超阈值 `SIGN_BACKLOG_WARN`（如 5 万条）降级为"链写入+延迟补签"并告警。**HSM TPS 预算**：单实例 SM2 签名基准 ≥2000 TPS（待压测，AC-10），批签名后审计链 HSM 占用 ≪ 主链路。

**验签（对账校验）**：重建链 → 校验每条 `chainHash` 属该批 Merkle 树 → 校验 Merkle 根签名 → Merkle 根比对外部锚定；断链/验签失败 → P1 告警 + 工单 + 定位 seqNo 区间（REQ-U15）。

### 4.4 病毒扫描状态机

```
Quarantined(隔离暂存) → Scanning(异步扫描,禁分发) → Clean(入库) 
                                  └─→ Infected(阻断,告警,人工) 
```

- 扫描吞吐 ≥2GB/min（独立集群，非主链路）；`Scanning` 状态禁止任何分发；`Infected` 阻断并触发安全告警。

### 4.5 对账状态机 + 回执解析

```
Sent ──回执匹配──→ Matched
  ├─不匹配──→ Mismatch ──升级+人工──→ Resent(保留原序号防重放)
  └─超时(120min)──→ Timeout ──升级+重发──→ Resent
```

- 匹配键 = `批次号 + 文件标识 + 业务流水号`；回执解析按 `PeerChannel.protocolVariant` 选择解析器（SWIFT FIN/FileAct、CIPS ISO 20022）；Mismatch/Timeout 升级人工并保留原单调序号防重放。

### 4.6 文件签名防重放

`fileSignature = SM2-Sign(SM3(fileContent‖timestamp‖monotonicSeq))`；`monotonicSeq` 由 StateCenter 持久化生成（`GET_INCR /api/v1/seq`），切换不回退（REQ-U11）。

### 4.7 限流背压

入口 = 有界队列（`QUEUE_CAP=10000`）+ 令牌桶（`RATE=500MB/s` 聚合）+ 单机构配额仲裁（`perOrgQuota` 可配）；资源耗尽返回 429（客户端退避）/503（服务端熔断）；按优先级队列出队，防高优挤死低优。

---

## 五、数据模型详细设计（DDL）

### 5.1 业务库（关系型）

```sql
-- 传输任务（计量/对账/配额对象）
CREATE TABLE transfer_task (
  task_id        VARCHAR(64)  PRIMARY KEY,
  idempotency_key VARCHAR(255) NOT NULL,
  biz_system     VARCHAR(64)  NOT NULL,
  priority       TINYINT      NOT NULL DEFAULT 5,
  channel_id     VARCHAR(64)  NOT NULL,
  direction      VARCHAR(8)   NOT NULL,            -- UPLOAD/DOWNLOAD
  retry_policy   JSON,
  deadline       BIGINT,
  status         VARCHAR(16)  NOT NULL,            -- 见 §4.1
  create_time    BIGINT       NOT NULL,
  UNIQUE KEY uk_idem_key (idempotency_key)          -- 幂等最终权威（ADR-7）
);

-- 文件项
CREATE TABLE file_item (
  file_id     VARCHAR(64) PRIMARY KEY,
  task_id     VARCHAR(64) NOT NULL,
  file_name   VARCHAR(255) NOT NULL,
  size        BIGINT      NOT NULL,
  chunk_count INT         NOT NULL,
  chunk_size  INT         NOT NULL,
  sha256      VARCHAR(64),
  sm3         VARCHAR(64),
  signature   VARCHAR(256),
  status      VARCHAR(16) NOT NULL,
  INDEX idx_task (task_id)
);

-- 分片记录（位点落 StateCenter，详情可落对象存储）
CREATE TABLE chunk_record (
  chunk_id        VARCHAR(64) PRIMARY KEY,
  file_id         VARCHAR(64) NOT NULL,
  chunk_no        INT         NOT NULL,
  chunk_fp        VARCHAR(64),
  storage_ref     VARCHAR(255),
  progress        INT,
  retry_count     INT         DEFAULT 0,
  status          VARCHAR(16) NOT NULL,
  UNIQUE KEY uk_file_chunk (file_id, chunk_no),
  INDEX idx_file (file_id)
);

-- 传输记录（幂等命中/对账/审计关联）
CREATE TABLE transfer_record (
  record_id       VARCHAR(64) PRIMARY KEY,
  task_id         VARCHAR(64) NOT NULL,
  file_id         VARCHAR(64),
  idempotency_key VARCHAR(255) NOT NULL,
  direction       VARCHAR(8),
  channel_id      VARCHAR(64),
  start_time      BIGINT,
  end_time        BIGINT,
  result          VARCHAR(16),
  checksum        VARCHAR(64),
  INDEX idx_idem (idempotency_key),
  INDEX idx_task (task_id)
);

-- 对账记录
CREATE TABLE recon_record (
  batch_no     VARCHAR(64) PRIMARY KEY,
  channel_id   VARCHAR(64) NOT NULL,
  match_key    VARCHAR(255) NOT NULL,
  status       VARCHAR(16) NOT NULL,            -- Sent/Matched/Mismatch/Timeout/Resent
  receipt_hash VARCHAR(64),
  timeout_ms   BIGINT      DEFAULT 7200000,     -- 120min
  create_time  BIGINT,
  INDEX idx_status (status)
);

-- 通道配置（五维参数）
CREATE TABLE peer_channel (
  channel_id    VARCHAR(64) PRIMARY KEY,
  org_name      VARCHAR(128),
  protocol_type VARCHAR(16),                     -- SFTP/FTPS/HTTPS/AS2/SWIFT/CIPS
  protocol_var  VARCHAR(32),                     -- FileAct/FIN/ISO20022...
  host          VARCHAR(128),
  port          INT,
  cert_ref      VARCHAR(128),
  ip_whitelist  VARCHAR(512),
  encoding      VARCHAR(16) DEFAULT 'UTF-8',     -- 注意 GBK 等本地编码
  sign_policy   VARCHAR(32),
  timing_policy VARCHAR(32),
  status        VARCHAR(16)
);
```

### 5.2 独立审计存储（独立实例 + 查询岗只读视图）

```sql
CREATE TABLE audit_record (
  audit_id        VARCHAR(64) PRIMARY KEY,
  seq_no          BIGINT       NOT NULL,          -- 链内单调递增（防重排）
  record_id       VARCHAR(64),
  idempotency_key VARCHAR(255),
  checksum        VARCHAR(64),
  operator        VARCHAR(64),
  op_type         VARCHAR(32),
  file_ref        VARCHAR(255),
  channel_id      VARCHAR(64),
  event_time      BIGINT       NOT NULL,
  result          VARCHAR(16),
  prev_hash       VARCHAR(64)  NOT NULL,          -- 指向前链尾 chainHash
  chain_hash      VARCHAR(64)  NOT NULL,          -- SM3(prevHash‖recordHash‖seqNo‖eventTime)
  signature       VARCHAR(256),                   -- 批签名（Merkle 根签名）
  signer_cert_id  VARCHAR(64),
  key_version     VARCHAR(16),
  merkle_index    BIGINT,                         -- 所属 Merkle 批
  sign_state      VARCHAR(16) DEFAULT 'PENDING_SIGN', -- 异步补签状态
  store_location  VARCHAR(16) DEFAULT 'DB_LIVE',  -- DB_LIVE / WORM_ARCHIVE
  retention_until BIGINT       NOT NULL,          -- ≥5 年保留
  UNIQUE KEY uk_seq (seq_no),                     -- 保序防重排
  INDEX idx_idem (idempotency_key),
  INDEX idx_record (record_id)
);
-- 查询岗只读视图（A-5）：仅 SELECT，独立审计账号，禁止业务写账号访问
CREATE VIEW audit_readonly AS SELECT * FROM audit_record;
```

> **跨存储联合查询（A-5）**：`audit_record`（独立审计存储）与 `transfer_record`（业务库）物理隔离，**禁止跨库 JOIN**；追溯/对账由 AuditService 以 `record_id`/`idempotency_key` 为关联键两次查询后应用层组装，全部经审计查询岗只读凭证。

### 5.3 StateCenter KV 结构（强一致）

| Key 模式 | Value | 用途 |
|----------|-------|------|
| `idem:{idemKey}` | `recordId` | 幂等快速查重（辅助，权威仍为索引） |
| `chunk:done:{fileId}` | `set<chunkNo>` | 断点续传位点 |
| `seq:global` | `integer` | 防重放单调序号（GET_INCR） |
| `seq:audit` | `integer` | 审计 seqNo 分配 |

---

## 六、安全详细设计

### 6.1 四权分离 RBAC 角色表（D3 / SD §8.3）

| 角色 | 权限 | 互斥 |
|------|------|------|
| FS_Transfer_Initiator | 创建/取消/查询传输任务 | × 审计导出审批 |
| FS_Channel_Manager | 配置 PeerChannel | × 安全策略 |
| FS_Security_Policy | 配置加密/扫描策略 | × 通道管理 |
| FS_Audit_Write | 写入审计链（仅 INSERT/APPEND） | 四权互斥 |
| FS_Audit_Query | 审计查询（只读视图） | — |
| FS_Audit_Export | 审计导出（需审批） | × 写入 |
| FS_Compliance_Seal | 合规封存审批（第二人） | × 写入/导出 |
| FS_Key_Manager | 密钥管理（CRYPTO 协同，双人复核） | × 其余 |

- **RBAC SoD 冲突检测由 IAM 统一提供**（A-7/P2-3）：FS 仅消费角色与令牌，分配冲突由 IAM 在分配环节拒绝。

### 6.2 合规封存双人审批流程

```
用户(Export) → 提交封存/导出申请 → IAM 路由至第二人(Compliance_Seal)审批
  → 审批通过 → Lifecycle 执行封存(置 retention_until, WORM 锁定) → 动作写审计
  → 审批拒绝 → 终止
任何角色默认无 delete，仅逻辑封禁（无物理删除）。
```

### 6.3 WORM 迁移详细（A-6）

```
Lifecycle.schedule():
  batch = SELECT * FROM audit_record
          WHERE store_location='DB_LIVE'
            AND (now - event_time > MIGRATE_WINDOW(90d)            -- 时间窗口
                 OR live_size > MIGRATE_BYTES_THRESHOLD)          -- 或量阈值
          ORDER BY seq_no LIMIT BATCH
  for r in batch:
    ifNotExistWORM(r.seq_no):                                     -- 幂等迁移（去重键 seq_no）
       putWORM(r, retentionUntil>=5y)                             -- 对象锁生效
       UPDATE audit_record SET store_location='WORM_ARCHIVE' WHERE seq_no=r.seq_no
-- 验证读取源：对账/追溯优先读 WORM_ARCHIVE；迁移未完成区间读 DB_LIVE 并标"待归档"
```

---

## 七、部署与配置

### 7.1 部署清单

| 组件 | 副本 | 资源（req/limit） | 依赖 |
|------|------|-------------------|------|
| API Gateway | 3+（HPA） | 2C4G | IAM、StateCenter |
| Scheduler | 2 | 2C4G | StateCenter、CryptoClient |
| Transfer Engine | 5+（HPA） | 4C8G | StateCenter、Storage、CryptoClient |
| VirusScan Worker | 3+ | 4C8G | MQ(scan)、Storage |
| AuditService | 3 | 2C4G | 独立审计存储、WORM、CryptoClient |
| Reconciliation | 2 | 2C4G | StateCenter、PeerChannel |
| Lifecycle | 1 | 1C2G | Storage、WORM |
| **StateCenter** | **5（3 同城双 AZ + 2 第三 AZ 仲裁）** | 8C16G SSD | — |
| **Kafka** | 3  broker（3 副本） | 8C16G | 分区按 taskId 哈希；topic: scan/audit-sign/recon |
| 业务库 | 主从 + 分库 | — | — |
| 独立审计存储 | 独立实例 | — | 仅 INSERT 账号 |
| WORM 归档 | 合规对象存储（对象锁） | — | — |

### 7.2 关键配置项（application.yml 示意）

```yaml
fs:
  chunk: { default-size: 8MB, min: 4MB, max: 64MB }
  idempotency: { window: 7d, authority: UNIQUE_INDEX }
  rate-limit: { queue-cap: 10000, rate: 500MB/s, per-org-quota: true }
  virus-scan: { throughput-min: 2GB/min, scan-state: SCANNING }
  audit: { batch-size: 1000, sign-backlog-warn: 50000, retention: 5y, migrate-window: 90d }
  crypto: { sign-endpoint: "/kms/v1/sm2/sign", fallback: PENDING_SIGN }
  recon: { timeout: 120min }
  ha: { rpo-core: 0, rto-core: 5min }
```

---

## 八、错误码总表

| code | HTTP | 含义 | 处理 |
|------|------|------|------|
| OK | 200 | 成功 | — |
| DUPLICATE | 409 | 幂等命中，返回 `existingRecordId/status/result` | SDK 按终态解包（A-1），PROCESSING 轮询 |
| MISSING_IDEM_KEY | 400 | 缺幂等键 | 客户端补键 |
| INVALID_CHUNK | 400 | 分片越界/指纹不符 | 重传该分片 |
| CHUNK_TIMEOUT | 408 | 分片超时（30min/4h） | 触发 Retrying |
| RATE_LIMITED | 429 | 限流（令牌桶/配额） | 客户端退避 |
| SERVICE_UNAVAILABLE | 503 | 熔断/背压 | 客户端退避重试 |
| KEY_NOT_FOUND | 502(from CRYPTO) | 密钥未就绪 | 审计签名降级 PENDING_SIGN |
| HSM_BUSY | 502 | HSM 过载 | 异步队列退避 |
| INVALID_KEY_STATE | 502 | 密钥非 Active | 告警，切版本 |

---

## 九、容量与压测方案（映射 PRD §7.2b / AC-10）

| 项 | 常态 | 峰值 | 压测验证 |
|----|------|------|----------|
| 单路吞吐 | ≥200MB/min | ≥400MB/min | 单路基准压测 |
| 并发任务 | ≥100 | ≥300 | 并发梯度压测 |
| 日终 5TB/4h | 聚合 ≥355MB/s | — | 全链路日终模拟 |
| 出口带宽 | ≥500MB/s | — | 带宽冗余验证 |
| 扫描吞吐 | ≥2GB/min | — | 独立集群压测 |
| 加解密 | ≥2GB/min/节点 | 多节点扩展 | CRYPTO 联调压测 |
| **HSM 审计签名** | **批签名 ≪2000 TPS×批大小** | — | **AC-10 容量基线（A-4）** |

> **CI 门禁映射（A-8/D7）**：AC-9.1~9.5（审计防篡改，含重写整链检测/跨存储查询/WORM 保留）、AC-10（容量基线含签名缓冲水位）、AC-11（RPO=0 故障切换）、AC-12（对账）、AC-13.1~13.6（幂等含并发命中 PROCESSING）均作为 Release 门禁，任一失败阻断发布；"不可测=不可发布"。

---

## 十、评审遗留项 A-1~A-8 闭环验证

| 评审项 | 详设落地位置 | 验证 |
|--------|--------------|------|
| A-1 幂等 409 终态解包 | §3.1 SDK `pollUntilTerminal` + §2 错误码 DUPLICATE + §4.2 判定 | AC-13.6 并发命中 PROCESSING |
| A-2 幂等权威源 | §4.2 DDL `uk_idem_key` + failover 流程 | 切换窗口压测 |
| A-3 审计签名端点 | §3.2 端点参数 + 降级模式 | #FS-AUDIT-SIGN 接口验收 |
| A-4 写放大缓解 | §4.3 Merkle 批签名 + 异步队列 + TPS 预算 | AC-10 压测 |
| A-5 跨存储查询 | §5.2 只读视图 + 应用层组装 | AC-9.4 跨存储追溯 |
| A-6 WORM 迁移 | §6.3 迁移伪代码 + 验证读取源 | AC-9.5 保留验证 |
| A-7 选型/规格 | §7 部署清单 + 配置项 | 部署评审 |
| A-8 验收可测化 | §9 CI 门禁映射 | 流水线配置 |

---

## 十一、待确认问题（带入详设评审）

| # | 问题 | 影响详设点 | 需确认角色 |
|---|------|-----------|-----------|
| 11 | 409 终态解包细则（A-1 已定，待终审裁） | §3.1/§4.2 | 技术负责人 |
| 12 | 审计签名密钥轮换/机构国密互认 | §3.2/§6 | 安全/CRYPTO 负责人 |
| 13 | HSM SM2 签名 TPS 基准压测确认 | §4.3/§9 | 架构/研发 |
| 14 | WORM 检索性能与归档选型 | §5.2/§6.3 | 研发/合规 |
| 15 | 病毒扫描引擎选型与集群容量 | §4.4/§7 | 技术负责人 |
| 16 | SWIFT/CIPS 接入资源与排期 | §2/§4.5 | 技术负责人 |
| 17 | CRYPTO 审计签名端点可用性（#FS-AUDIT-SIGN） | §3.2 降级模式 | 安全/CRYPTO 负责人 |

---

> **文档状态**：FS 详细设计 v1.0 已依据 PRD v1.4 与 SD v1.1（含概要设计评审 A-1~A-8 整改结论）完成接口 schema、SDK 封装、核心机制伪代码、完整 DDL、安全 RBAC、部署配置、错误码、容量压测与 CI 门禁映射，可作为编码与单元/集成测试设计输入。
> **下一步**：请技术架构 + 系统设计 + 安全架构师评审本详细设计，重点确认 §3.2（CRYPTO 签名端点契约 #FS-AUDIT-SIGN）、§4.3（写放大压测阈值）、§7（部署规格）；评审结论沉淀至设计文档/02-FS 目录，遗留项拆为事项指派负责人。
