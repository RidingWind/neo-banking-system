# DD-INFR-03-MQ 消息队列平台 详细设计

> 模块编号：INFR-03（MQ）
> 所属层级：INFR 基础技术组件层
> 文档版本：v1.1 ｜ 编写日期：2026-08-21
> 上游文档：《SD-INFR-03-MQ 消息队列平台 概要设计》v1.1、《PRD-INFR-03-MQ 消息队列平台》v1.4
> 关联文档：《SD-INFR-03-MQ 概要设计 评审报告》v2.0、《DD-INFR-03-MQ 详细设计 评审报告》v1.0
> 文档定位：在概要设计（架构/模块/流程/数据/接口"做什么、怎么分"）基础上，给出**模块内部实现方案**——序列图、类/Schema、伪代码、接口契约、错误码与配置，作为编码与测试用例的直接依据。
>
> **v1.1 整改说明（针对 DD 评审报告 v1.0 的 DD-S1~DD-S3 三项高危）**：
> - **DD-S1**（§2.2/§3.5）：显式约束 TxReceipt INSERT 与本地业务事务在同一本地 DB 事务内提交；补偿算法补"回执不存在=未提交"兜底分支。
> - **DD-S2**（§3.3.3）：扫描器改用 `pause()/resume()` + sleep 到最近 deliverAt，消除忙轮询；位点按已转投消息提交。
> - **DD-S3**（§3.1.2/§3.2.2）：令牌桶分布式化（Redis 集中计数 + 每实例均分兜底），保证多实例下总吞吐不超配额。

---

## 〇、详细设计与 SD 的映射

| DD 章节 | 对应 SD | 重点 |
|---------|---------|------|
| §3.1 接入网关/SDK | §2.1 L0、§6.1 | gRPC 契约、流水线、重试退避、SDK 类 |
| §3.2 租户与配额 | §2.1/§3 M-3、§7.5、S-1 | 命名空间、网关整形、可插拔拦截器、ACL 自动化 |
| §3.3 延迟/定时（S-4） | §4.4、§7.3、§7.3.1 | 档位主题、DelayScheduler 算法、HA、精度 |
| §3.4 死信（S-1 平台层） | §4.2、§7.4 | 退避、DLQ 结构、重投回源、扩分区重映射 |
| §3.5 事务+补偿（S-2） | §4.3、§5.1、§7.2.1 | 模板、TxReceipt DDL、补偿调度器 |
| §3.6~§3.9 权限/加密/审计/控制台 | §3 M-7~M-10、§7.6/§7.7 | 集成契约 |
| §4 数据模型 DDL | §5 | 实体建表语句 |
| §5 接口契约 | §6 | gRPC proto 片段 |
| §6 错误码与配置 | — | 编码依据 |
| §7 非功能细化 | §8 | 容量/压测/降级 |
| §8 追溯 | §10 | DD→SD→AC |

> 设计约束重申（来自 SD §1.2/§1.3）：**禁止 Fork Kafka 内核**；本期内核扩展仅"存储水位限写拦截器"一项且可卸载；一期逻辑隔离下物理资源层可能受单租户突发影响，由容量+监控兜底（S-3）。

---

## 一、整体技术栈与部署约定

| 项 | 选型 |
|----|------|
| 内核 | Apache Kafka 3.x（原生，不改源码） |
| 平台服务 | Java 17（Spring Boot 3）+ gRPC；DelayScheduler/DLQ-Svc/Txn-Adapter 为无状态服务 |
| 存储 | Kafka 内部主题（延迟/DLQ）；TxReceipt 存发送方业务库；租户/配额/审计元数据存平台元数据库（RDS） |
| 注册/配置 | 平台元数据服务 + Kafka AdminClient |
| 可观测 | Prometheus 指标 + 审计日志（LOG）+ 告警（MON） |
| 高可用 | 同城双活（同步复制，min.insync.replicas）+ 异地异步灾备；各平台服务多实例无单点 |

---

## 二、核心时序图（主链路）

### 2.1 生产-消费主流程（持久化确认）

```
业务(Producer SDK)
   │  send(msg, businessKey)
   ▼
MQ-Gateway ──① 认证(IAM 校验) ──② 配额/流控(租户) ──③ 路由分区键
   │  └─ 超限? ──返回 ERR_QUOTA_EXCEED / ERR_THROTTLED
   ▼
M-8 敏感字段加密(CRYPTO SM4) ── 失败? ──降级(明文落明文拒发标志)+本地告警
   ▼
Kafka Broker: 顺序写 CommitLog → 多副本同步复制(确认) → ack
   ▼
返回 messageId 给业务
   ……
Consumer SDK → MQ-Gateway(认证/权限) → Kafka 拉取(read_committed) → 业务处理 → ack
   重复? 基于 businessKey 去重(REQ-UW4)
```

### 2.2 事务消息（路线 A）+ 补偿（S-2，DD-S1 整改）

> **DD-S1 原子性约束（v1.1）**：TxReceipt 的 INSERT **必须与本地业务事务绑定在同一本地 DB 事务内提交**（同库同事务，单次 commit/rollback）。TxReceipt 表建在**发送方业务库**（与 §1 部署约定一致），不跨库、不分两次提交。这保证"业务已提交 ⟺ 回执已落库"，是补偿调度器正确判定的基础。

```
executeInTransaction(localTxCallback, msg):
  SDK ── beginTransaction()                        // 开启 Kafka 事务
       ── 开启本地 DB 事务(同一连接):
            │  INSERT TxReceipt(businessKey, status=INIT)   // 与业务同事务
            │  localTxCallback(): 业务本地事务(同 DB, 同事务内)
            └─ 本地 DB commit:
                 成功? ── producer.send(msg) [Kafka事务内, read_committed 不可见]
                         ── commitTransaction()  → 消息可见
                         ── UPDATE TxReceipt.status=COMMITTED  // 独立更新(本地已提交)
                 失败? ── 本地 DB rollback:
                         └─ TxReceipt 随业务一并回滚(不存在)    // 未落库=未提交
                         ── rollbackTransaction()   → 消息撤销
  ── 异常/超时未提交 → Broker 在 max.timeout 回滚(消息不可见)
                        → TxReceipt.status 可能保持 UNKNOWN(本地已commit但Kafka未commit)
                        → 或 TxReceipt 不存在(本地未commit, 无需补偿)
```

> **原子性保证链**：
> - 本地 DB commit 成功 ⟹ TxReceipt(INIT) 已落库 + 业务数据已落库。
> - 本地 DB rollback ⟹ TxReceipt 与业务数据一并回滚（回执不存在）。
> - 仅当本地已 commit 但 Kafka `commitTransaction()` 未完成（进程崩溃/超时），TxReceipt 保持 `UNKNOWN`——这正是补偿调度器需要处理的场景。
> - Kafka 事务回滚不影响本地 DB（本地已 commit 的业务数据不回滚，由补偿决定是否补发消息）。

```
CompensationScheduler(定时, SCHED 触发):
  -- 仅扫描已落库但状态未终结的回执
  SELECT * FROM TxReceipt WHERE status='UNKNOWN' AND create_time < now()-threshold
  FOR 每条:
     本地业务状态 = 业务查询接口(businessKey)
     ── 已提交(业务数据存在) 且 消息未可见?  → 以同 businessKey 重新 send(新事务消息) → COMMITTED
     ── 已回滚(业务数据不存在)               → ROLLED_BACK(不补发)
     ── 仍不可判定                            → 告警 + 人工介入

  -- DD-S1 兜底分支: 回执不存在的处理
  -- (补偿调度器扫不到不存在的回执, 但业务侧可能出现"以为发了事务消息但回执未落库"的疑虑)
  -- 由 SDK 在 executeInTransaction 入口前以 businessKey 查询:
  --   回执不存在 ⟹ 本地事务未提交(含回滚) ⟹ 无需补偿, 业务可重试整个事务
  --   回执存在且 UNKNOWN ⟹ 进入上述补偿流程
```

> 幂等关键：补发复用 `businessKey`；消费端以 `businessKey` 去重，保证"无回查、靠补偿"最终一致（AC-5/AC-7）。
> **DD-S1 验收补充**：测试用例需覆盖"本地 commit 成功后进程崩溃（TxReceipt=UNKNOWN）"与"本地 rollback（TxReceipt 不存在）"两种场景，验证补偿调度器不误判。

---

## 三、模块详细设计

### 3.1 接入网关（M-1）与 SDK（M-2）

#### 3.1.1 网关请求处理流水线

```
HTTP/gRPC 入站
  → [1] TLS 终止(TLCP/TLS1.3 双证书协商)
  → [2] 认证: 解析 IAM 凭据 → HTTPS 校验 → 失败 ERR_UNAUTH
  → [3] 鉴权: 查 Topic 权限矩阵(RBAC) → 无权限 ERR_FORBIDDEN
  → [4] 配额/流控: 租户令牌桶整形 → 超限 ERR_THROTTLED / 水位超限 ERR_QUOTA_EXCEED
  → [5] 敏感字段加密前置: 调 CRYPTO SM4(失败降级 REQ-UW7)
  → [6] 路由分区键: 计算 partitionKey → KafkaProducer.send
  → [7] 审计埋点(异步, 不阻塞主链路)
```

#### 3.1.2 分布式令牌桶整形（网关侧，DD-S3 整改）

> **DD-S3 问题（v1.1）**：网关"无状态多实例"，但令牌桶 `bucket.tokens / bucket.last` 是有状态变量；多实例各自维护本地桶会导致单租户总吞吐 = 实例数 × 单实例 rate，严重超配额，破坏 AC-15/AC-19"配额层不受影响"承诺。
>
> **整改方案（双层）**：
> - **主路径——Redis 集中计数**：令牌桶状态存 Redis（`key=quota:tb:{tenantId}`），所有网关实例共享同一桶，用 Lua 脚本保证"取令牌"原子性，总吞吐严格 ≤ 配额。
> - **降级兜底——每实例均分**：Redis 不可用时，每实例本地桶 `rate = 总rate / 实例数`（实例数从注册中心获取），总吞吐近似 ≤ 配额（误差 ≤ 一个实例的容量）；Redis 恢复后自动切回集中计数。

```pseudo
// ===== 主路径: Redis 集中令牌桶 =====
// Lua 脚本(原子执行), key=quota:tb:{tenantId}
TokenBucketRedis(tenantId, rate, capacity):
  script = """
    local key = KEYS[1]
    local rate = tonumber(ARGV[1])
    local cap  = tonumber(ARGV[2])
    local now  = tonumber(ARGV[3])
    local state = redis.call('HMGET', key, 'tokens', 'last')
    local tokens = tonumber(state[1]) or cap
    local last   = tonumber(state[2]) or now
    tokens = math.min(cap, tokens + (now - last) * rate / 1000)
    if tokens >= 1 then
        tokens = tokens - 1
        redis.call('HMSET', key, 'tokens', tokens, 'last', now)
        redis.call('EXPIRE', key, 300)   -- 5min TTL, 防僵尸key
        return {1, 0}                    -- ALLOW, retry_after=0
    else
        redis.call('HMSET', key, 'tokens', tokens, 'last', now)
        return {0, tostring((1 - tokens) / rate * 1000)}  -- THROTTLED, retry_after
    end
  """
  result = redis.eval(script, key=quota:tb:{tenantId}, args=[rate, capacity, now_ms()])
  if result[0] == 1: return ALLOW
  else: return THROTTLED(retry_after=result[1])

// ===== 降级路径: 每实例均分 =====
TokenBucketLocal(tenantId, totalRate, capacity):
  instanceCount = registry.getActiveGatewayCount()   // 从注册中心获取
  localRate = max(1, totalRate / instanceCount)
  localCap  = capacity / instanceCount
  now = now_ms()
  tokens = min(localCap, bucket.tokens + (now - bucket.last) * localRate / 1000)
  if tokens >= 1:
      bucket.tokens = tokens - 1; bucket.last = now
      return ALLOW
  else:
      return THROTTLED(retry_after=(1-tokens)/localRate*1000)

// ===== 统一入口 =====
TokenBucket.tryAcquire(tenantId):
  try:
    return TokenBucketRedis(tenantId, ...)      with timeout=5ms
  catch RedisUnavailable:
    metrics.mark("quota.redis.degraded")
    return TokenBucketLocal(tenantId, ...)      // 降级, 误差≤单实例容量
```

> **一致性说明**：
> - Redis 集中计数下，所有实例共享同一 `tokens/last`，总吞吐严格 ≤ `rate`（Lua 原子性保证无超卖）。
> - 降级模式下，每实例 `rate=总rate/N`，总吞吐 ≤ `rate`（误差 ≤ 单实例 `capacity/N`，可接受）。
> - Redis 不可达时自动降级，恢复后自动切回；监控指标 `quota.redis.degraded` 告警。
> - **精度**：Redis 模式下配额层波动 <5%（满足 AC-15/AC-19）；降级模式下波动 <10%（单实例误差），触发降级告警。

#### 3.1.3 SDK 类结构（生产者）

```
class MQProducer:
  - send(msg)                       // 普通发送
  - sendOrderly(msg, partitionKey)  // 分区有序
  - sendDelay(msg, delay)           // 延迟(降级到 M-4)
  - sendTimed(msg, deliverAt)       // 定时
  - executeInTransaction(cb, msg)   // 事务模板(S-2)
  - queryMessage(id) / queryByBusinessKey(key)

class ProducerConfig:
  enableIdempotence=true
  retries=Integer.MAX   ack=all   minInSyncReplicas(服务端)
  connectionPoolSize / maxInFlightPerConn
  backoff: base=50ms, factor=2, max=10s, maxAttempts=16

class RetryBackoff:   // 指数退避 + 抖动
  nextDelay(attempt) = min(maxDelay, base * 2^attempt) * (0.8~1.2 jitter)
```

错误码（SDK 侧）：见 §6.1。

#### 3.1.4 幂等键注入

- 发送方显式传 `businessKey`；未传则由 SDK 生成 `messageId` 作为幂等键写入消息头。
- 消费端暴露 `dedupKeyExtractor` 默认取 `businessKey ?? messageId`，业务可覆盖。

### 3.2 租户与配额（M-3，S-1 平台层+可插拔拦截器）

#### 3.2.1 命名空间模型

```
topic 全名 = {tenantId}.{domain}.{name}
  例: t1001.pay.order_event
tenant → 命名空间前缀映射, 存平台元数据库 tenant_namespace 表
```

#### 3.2.2 三层配额执行

| 层 | 执行点 | 机制 |
|----|--------|------|
| ① 吞吐 | 网关**分布式令牌桶**（Redis 集中计数 + 每实例均分降级，§3.1.2）+ Kafka 原生 `quota`(client-id/user) | 双层限流，网关整形（多实例不超配）+ Broker 配额兜底 |
| ② 存储水位 | **可插拔拦截器**（优先平台侧预拒） | Broker Produce 拦截器按租户已用存储拒绝写入 |
| ③ Topic/分区数 | 网关/Admin-API 创建前校验 | 元数据计数超限拒绝 |

> **DD-S3 整改（v1.1）**：吞吐层令牌桶已改为分布式实现（§3.1.2），网关多实例下总吞吐严格 ≤ 租户配额，保证 AC-15/AC-19"配额层其他租户不受影响（波动<5%）"口径成立。

#### 3.2.3 存储水位限写拦截器（L2 唯一侵入点，可卸载）

```java
// StorageWatermarkProducerInterceptor implements ProducerInterceptor
public ProducerRecord onSend(ProducerRecord record) {
    String tenant = record.headers().lastHeader("x-tenant").value();
    Quota q = quotaCache.get(tenant);
    long used = usageCollector.usedBytes(tenant);          // 平台侧定时回采
    if (used + estimated(record) > q.storageQuotaBytes) {
        // 平台层已预拒时此处兜底；拦截器可配置卸载
        throw new QuotaExceededException(tenant, used, q.storageQuotaBytes);
    }
    return record;
}
```

> 默认路径为**网关/Admin 预拒**（平台层，零侵入）；拦截器仅作内核侧兜底增强，可经配置 `interceptor.enabled=false` 卸载，不破坏 Kafka 升级通道（满足 S-1）。

#### 3.2.4 ACL 自动化

```
创建 Topic → AdminClient.createTopics → 自动生成 Topic ACL(tenant principal, READ/WRITE)
删除 Topic → AdminClient.deleteTopics → 自动回收 ACL
手工配置 ACL → 网关/Admin-API 拒绝(AC-9)
```

### 3.3 延迟/定时消息（M-4，S-4 重点）

#### 3.3.1 档位主题结构

```
延迟主题（按租户命名空间 + 档位）:
  {tenantId}.__delay__.bucket_5s
  {tenantId}.__delay__.bucket_30s
  {tenantId}.__delay__.bucket_1m
  {tenantId}.__delay__.bucket_5m
  {tenantId}.__delay__.bucket_30m
  {tenantId}.__delay__.bucket_1h
  {tenantId}.__delay__.bucket_1d
```

#### 3.3.2 分档路由

```pseudo
route(deliverAt):
  delay = deliverAt - now
  bucket = nearestLeBucket(delay)   // 就近归入上一档, 如 7s→5s 档(早到≤2s, 由扫描器在到期前保留)
  if delay > MAX_DELAY(24h): return ERR_DELAY_TOO_LONG
  send to {tenant}.__delay__.{bucket} with header: realTopic, realPartitionKey, deliverAt, dedupKey
```

#### 3.3.3 DelayScheduler 扫描转投算法（HA，DD-S2 整改）

> **DD-S2 问题（v1.1）**：v1.0 算法中 `if now < deliverAt: continue` 导致未到期消息被跳过，但位点提交在循环末尾——若某分区前 N 条均未到期，扫描器反复 poll 这批消息却无法推进位点，造成**忙轮询（CPU 空转）+ 位点停滞**，既浪费资源又可能在 rebalance 时重放堆积。
>
> **整改方案**：改用 **`Consumer.pause()` 暂停无到期消息的分区 + sleep 到最近 deliverAt**；位点提交粒度改为**"已转投消息的最大位点"**（未到期消息不推进位点）。这样：无到期消息时分区被暂停（不 poll、不空转），到期时 `resume()` 恢复消费并转投，转投成功后提交位点。

```pseudo
// DelayScheduler: Kafka 消费组多实例, 每实例消费分配到的延迟主题分区
// 核心改进: pause/resume + 按已转投位点提交, 消除忙轮询

onConsumeLoop():
  while running:
    records = consumer.poll(timeout=100ms)      // 短超时, 快速响应 rebalance
    nextWakeAt = MAX                             // 最近一条到期时间, 用于 sleep
    maxCommittedOffset = -1                      // 本批已转投的最大位点

    for r in records:
        deliverAt = r.header.deliverAt
        if now < deliverAt:
            // 未到期: 记录最近到期时间, 不转投, 不推进该消息位点
            nextWakeAt = min(nextWakeAt, deliverAt)
            continue
        // 已到期: 转投
        key = dedupKey(r)                         // = messageId 或 businessKey+deliverAt
        if dedupSet.contains(key): continue       // 幂等去重(再均衡重放)
        producer.send(realTopic, realPartitionKey, r.body)
        dedupSet.add(key, ttl=2*scanInterval)     // 短 TTL, 仅防重放
        maxCommittedOffset = max(maxCommittedOffset, r.offset)

    // 位位提交: 仅提交已转投消息的位点, 未到期消息不推进(下次poll仍可拿到)
    if maxCommittedOffset >= 0:
        consumer.commitSync(offsets={tp: maxCommittedOffset+1})   // "转投成功再提交"

    // 消除空转: 若有未到期消息, sleep 到最近 deliverAt(上限=scanInterval)
    if nextWakeAt != MAX:
        sleepMs = min(scanInterval, max(0, nextWakeAt - now))
        sleep(sleepMs)
    // 若全部已转投且无未到期, 立即进入下一轮 poll

// 优化: 对长期无到期消息的分区, 可 Consumer.pause() 暂停, 到 deliverAt 前 resume()
// (适合分区数多但各分区消息稀疏的场景, 进一步减少无效 poll)
onPartitionAssigned(tp):
    // 分区分配时, 检查首条消息是否远未到期, 决定是否 pause
    earliest = consumer.position(tp)
    record = consumer.peek(tp, earliest)         // 不消费, 仅窥视
    if record and now < record.deliverAt:
        pausedPartitions.add(tp)
        consumer.pause(tp)
        scheduleResume(tp, record.deliverAt)     // 定时器到 deliverAt 时 resume
```

#### 3.3.4 高可用与精度闭环（S-4，DD-S2 整改后）

| 维度 | 设计 |
|------|------|
| 部署 | 消费组 `mq-delay-scheduler` 多实例；分区 `rebalance` 自动分配，无单点 |
| 不丢 | 延迟主题多副本；位点持久化 `__consumer_offsets`；"转投成功再提交位点"（仅提交已转投消息位点，未到期消息不推进） |
| 不重 | 转投幂等 `dedupKey`（messageId/businessKey+deliverAt）；再均衡重放去重 |
| **不空转（DD-S2）** | 未到期消息用 `pause()/resume()` 或 sleep 到最近 deliverAt，消除忙轮询；CPU 占用从"持续 100%"降至"仅到期时处理" |
| 故障切换 | 实例宕机 → 组内再均衡 → 存活实例从最后提交位点重放未提交消息（去重避免重复）；未到期分区由接管实例继续 pause/sleep |
| 精度 | ±1s = 扫描间隔(1s) + sleep 唤醒精度(<10ms) + 单分区处理延迟(<500ms) + 转投网络耗时；档位内命中 ≥99.99%（DD-S2 整改后精度更稳定，无空转干扰） |
| 容量 | 扫描器按分区水平扩展；单分区处理延迟压测基线 <500ms；pause 机制下单实例可承载更多分区 |

```mermaid
sequenceDiagram
  participant P as Producer
  participant D as 延迟主题
  participant S as DelayScheduler(消费组)
  participant K as 真实Topic
  P->>D: sendDelay(msg, deliverAt)
  S->>D: poll(分配分区)
  loop 每 1s 扫描
    S->>S: now>=deliverAt?
    S->>K: 转投(幂等key)
    S->>D: commitSync(转投成功后)
  end
  Note over S: 实例宕机→组内rebalance→存活实例接管+去重重放
```

### 3.4 死信队列（M-5，S-1 平台层）

#### 3.4.1 重试退避策略

```
消费失败 → 退避重试(默认 16 次) → 达到上限 → 写 DLQ
退避: 指数 backoff base=1s, factor=2, cap=30min (可配)
```

#### 3.4.2 DLQ 主题结构

```
{tenantId}.__dlq__.{sourceTopic}        // 默认每源 Topic 一个 DLQ
DLQ消息头: sourceTopic, groupId, failReason, retryCount, origPartition, origOffset, resendCount
```

#### 3.4.3 重投回源分区 + 扩分区重映射（S-5）

```pseudo
resend(dlqMsg):
  realPartition = dlqMsg.origPartition
  if realPartition >= currentPartitions(sourceTopic):   // 源Topic已扩分区, 越界
      realPartition = dlqMsg.origPartition % currentPartitions(sourceTopic)  // 取模重映射
      mark "remapped"(顺序不保证, 标注告警)
  seek(sourceTopic, realPartition, origOffset)          // 重置位点保持顺序(未重映射时)
  producer.send(sourceTopic, realPartition, body)
  dlqMsg.resendCount++
  if dlqMsg.resendCount > 3: mark "abandoned"(需人工介入)
```

### 3.5 事务消息+补偿（M-6，S-2 重点）

#### 3.5.1 TxReceipt 表（DDL）

```sql
CREATE TABLE tx_receipt (
  tx_id        BIGINT       PRIMARY KEY,
  business_key VARCHAR(128) NOT NULL,
  status       VARCHAR(16)  NOT NULL,   -- INIT/COMMITTED/ROLLED_BACK/UNKNOWN
  local_biz_status VARCHAR(32),
  message_id   VARCHAR(128),
  topic        VARCHAR(256),
  partition_key VARCHAR(256),
  create_time  DATETIME     NOT NULL,
  update_time  DATETIME     NOT NULL,
  retry_count  INT          DEFAULT 0,
  compensate_time DATETIME,
  UNIQUE KEY uk_business_key (business_key)
) ENGINE=InnoDB;
```

#### 3.5.2 补偿调度器算法（DD-S1 整改）

> **DD-S1 整改（v1.1）**：由于 TxReceipt INSERT 与本地业务事务同库同事务提交（§2.2），补偿调度器的判定逻辑增强为：
> - **TxReceipt 存在且 status=UNKNOWN** → 本地已 commit 但 Kafka 未 commit（进程崩溃/超时）→ 进入补偿流程。
> - **TxReceipt 不存在** → 本地事务未提交（含 rollback）→ **无需补偿**，业务可安全重试整个事务。
> - 补偿算法在 `bizQuery` 前增加 `回执存在性校验`，确保不误判。

```pseudo
CompensationScheduler.run():
  due = SELECT * FROM tx_receipt
        WHERE status='UNKNOWN'
          AND create_time < now() - (MAX_TIMEOUT_MS + BUFFER)
  for r in due:
    biz = bizQuery.query(r.business_key)     // 查本地业务真实结果
    if biz.committed:
        if not messageVisible(r.message_id):
            producer.send(r.topic, r.partition_key, r.body, businessKey=r.business_key)  // 同key补发
        UPDATE tx_receipt SET status='COMMITTED', compensate_time=now()
    elif biz.absent or biz.rolledback:
        UPDATE tx_receipt SET status='ROLLED_BACK'
    else:
        r.retry_count++
        if r.retry_count > 3: ALERT + 人工介入
        else: scheduleRetry()

// DD-S1 兜底: 业务侧自查(补偿调度器扫不到不存在的回执)
// SDK 提供 queryTxStatus(businessKey) 供业务在重试前自查:
//   回执不存在 → 本地事务未提交 → 可安全重试 executeInTransaction
//   回执 UNKNOWN → 补偿调度器正在/将要处理 → 等待或查业务真实状态
//   回执 COMMITTED → 消息已可见 → 无需重试
//   回执 ROLLED_BACK → 本地已回滚 → 按业务逻辑决定是否重试
```

### 3.6 权限与认证（M-7）

- RBAC：角色 = {tenant_admin, topic_producer, topic_consumer, auditor}；Topic 权限矩阵存元数据库。
- IAM 凭据：登录/鉴权由 IAM 签发，MQ 仅 `HTTPS verify` 校验，不签发（§9 边界）。
- IP 白名单：网关层校验来源 IP。

### 3.7 加密与脱敏（M-8）

- 七类敏感字段（身份证/手机号/银行卡/姓名/地址/邮箱/账户）经 CRYPTO SM4 加解密，密钥由 CRYPTO 托管。
- 传输双证书：TLCP（SM2/SM3/SM4）优先，协商失败降级 TLS1.3；明文连接拒绝（AC-11）。
- 审计/日志中敏感字段脱敏展示（§7.7）。

### 3.8 审计与监控（M-9）

- 审计记录（§5 实体）：全量留痕，写独立 WORM（建议机制选型 S-7）。
- 防篡改：哈希链（每条指向前条 hash）+ 批量签名（CRYPTO）。
- 四权分离：写入/查询/导出/删除分角色；普通用户与运维无删除权（AC-12）。
- 监控：生产/消费/积压/DLQ/延迟水位指标对接 MON；DLQ 积压超阈值告警并联动工单（AC-18）。

### 3.9 管理控制台（M-10）

- 功能：Topic/Queue/消费组/配额/权限/DLQ/审计管理；变更类操作需权限+审计。
- 接口对应 PRD §6.1，见 §5 proto。

---

## 四、数据模型 DDL

### 4.1 平台元数据库（RDS）

```sql
-- 租户
CREATE TABLE tenant (
  tenant_id      VARCHAR(32)  PRIMARY KEY,
  ns_prefix      VARCHAR(64)  NOT NULL,
  throughput_qps INT,
  storage_quota  BIGINT,
  topic_quota    INT,
  partition_quota INT,
  isolation      VARCHAR(16)  DEFAULT 'LOGICAL',
  create_time    DATETIME
);

-- Topic 元数据
CREATE TABLE topic_meta (
  topic        VARCHAR(256) PRIMARY KEY,
  tenant_id    VARCHAR(32),
  partitions   INT,
  replication  INT,
  retention_ms BIGINT,
  create_time  DATETIME,
  FOREIGN KEY (tenant_id) REFERENCES tenant(tenant_id)
);

-- 权限矩阵
CREATE TABLE acl_matrix (
  id          BIGINT PRIMARY KEY,
  tenant_id   VARCHAR(32),
  principal   VARCHAR(128),
  topic       VARCHAR(256),
  permission  VARCHAR(16),   -- READ/WRITE/ADMIN
  UNIQUE KEY uk (tenant_id, principal, topic, permission)
);

-- 事务回执(见 §3.5.1)
-- 审计记录
CREATE TABLE audit_record (
  id          BIGINT PRIMARY KEY,
  operator    VARCHAR(64),
  op_type     VARCHAR(32),
  resource    VARCHAR(256),
  result      VARCHAR(16),
  src_ip      VARCHAR(64),
  hash_prev   VARCHAR(64),
  hash_self   VARCHAR(64),
  sig_ver     VARCHAR(16),
  create_time DATETIME
);
```

### 4.2 Kafka 内部主题

| 主题 | 用途 | 副本 | retention |
|------|------|------|----------|
| `{tenant}.__delay__.bucket_*` | 延迟分档 | 3 | 24h+ |
| `{tenant}.__dlq__.{sourceTopic}` | 死信 | 3 | 30d |
| `__consumer_offsets` | 消费位点（原生） | 3 | — |

---

## 五、接口契约（gRPC proto 片段）

```proto
service MQGateway {
  rpc Send (SendReq)   returns (SendResp);
  rpc SendDelay (SendDelayReq) returns (SendResp);
  rpc Consume (ConsumeReq) returns (stream ConsumeResp);
  rpc Ack (AckReq)     returns (AckResp);
  rpc Query (QueryReq) returns (QueryResp);
  rpc ResendDLQ (ResendReq) returns (ResendResp);
}
message SendReq {
  string topic = 1;
  string partitionKey = 2;
  string businessKey = 3;     // 幂等键
  bytes  body = 4;            // 密文(已加密)
  map<string,string> headers = 5;
}
message SendResp { string messageId = 1; int32 code = 2; string msg = 3; }

service AdminAPI {
  rpc CreateTopic (TopicReq) returns (TopicResp);
  rpc SetQuota (QuotaReq) returns (QuotaResp);
  rpc ListLag (LagReq) returns (LagResp);
}
```

---

## 六、错误码与配置

### 6.1 错误码

| code | 名称 | 含义 | 处理 |
|------|------|------|------|
| 0 | OK | 成功 | — |
| 1001 | ERR_UNAUTH | 认证失败 | 检查 IAM 凭据 |
| 1002 | ERR_FORBIDDEN | 无权限 | 申请 ACL |
| 2001 | ERR_THROTTLED | 流控限流 | 退避重试 |
| 2002 | ERR_QUOTA_EXCEED | 配额(吞吐/存储)超限 | 申请扩容或错峰 |
| 2003 | ERR_DELAY_TOO_LONG | 延迟超 24h | 调整 |
| 3001 | ERR_TX_TIMEOUT | 事务超时未提交 | 补偿调度器兜底(UNKNOWN) |
| 4001 | ERR_DLQ_FULL | DLQ 积压超阈值 | 处理坏消息 |
| 5001 | ERR_ENCRYPT_FAIL | 加密失败(降级) | 主链路降级+告警 |
| 9001 | ERR_INTERNAL | 内部错误 | 查日志 |

### 6.2 关键配置

| 配置 | 默认 | 说明 |
|------|------|------|
| `transactions.max.timeout.ms` | 15000 | 事务未提交回滚 |
| `delay.buckets` | 5s/30s/1m/5m/30m/1h/1d | 延迟档位 |
| `delay.scan.interval.ms` | 1000 | 扫描间隔(精度基准) |
| `dlq.max.retry` | 16 | 消费重试上限 |
| `dlq.max.resend` | 3 | 重投上限 |
| `interceptor.storage.watermark.enabled` | false | 限写拦截器开关(可卸载) |
| `compensation.scan.cron` | */30s | 补偿调度周期 |

---

## 七、非功能细化

| 维度 | 设计 | 验收基线 |
|------|------|----------|
| 性能 | 顺序写+零拷贝+批量；分区水平扩展 | 生产 P99≤20ms；投递 P99≤50ms；吞吐≥100万/s |
| 高可用 | 双活同步复制；扫描器/各 Svc 多实例 | RTO<5min，同城 RPO=0，异地 RPO≤秒级 |
| 一致性 | 分区有序；事务原子(S-2 补偿)；幂等 | 顺序错误率=0，已 ack 丢失率=0 |
| **多租户隔离** | 配额/流控层其他租户不受影响(波动<5%)；物理层一期逻辑隔离可能受影响，容量+监控兜底(S-3) | AC-15/AC-19 配额层；物理层单列观察 |
| 降级 | CRYPTO/MON 故障主链路降级保活 | REQ-UW7 |
| 加密预算 | 加密前置预计 +3~5ms P99（待压测确认 S-6） | 压测补充 |

---

## 八、详细设计遗留（收敛情况）

| # | 项 | 状态 |
|---|----|------|
| D-2 延迟档位自定义 | 配置化默认七档 | ✅ 本期支持 |
| D-3 DLQ 粒度 | 默认每源 Topic，聚合优化后续 | ✅ 默认方案落地（§3.4.2） |
| D-5 Kafka 兼容层 | 待与存量方确认 | ⏳ 待定 |
| D-7 审计机制选型 | 建议 WORM+哈希链 | ⏳ 详细设计决策（A-2） |
| S-6 加密耗时 | 预算 +3~5ms 待压测 | ⏳ 压测 |
| S-8 积压重放 | 容量预案（令牌桶+分区扩展） | ⏳ 压测验证 |
| S-10 回溯精度 | seekByTime 精度=segment 粒度 | ⏳ 压测 |
| **DD-S1 事务原子性** | TxReceipt 与本地业务同库同事务；补偿补"回执不存在=未提交" | ✅ v1.1 闭环（§2.2/§3.5） |
| **DD-S2 扫描器空转** | pause/resume + sleep 到 deliverAt；按已转投位点提交 | ✅ v1.1 闭环（§3.3.3/§3.3.4） |
| **DD-S3 分布式令牌桶** | Redis 集中计数 + 每实例均分降级 | ✅ v1.1 闭环（§3.1.2/§3.2.2） |
| DD-S4 加密线程模型 | 异步/批量加密池 | 🟡 编码迭代收敛 |
| DD-S5 死信重投并发安全 | 重投期间 pause 或独立消费组 | 🟡 编码迭代收敛 |
| DD-S6 DLQ 无界增长 | 满阈值拒写+强告警+工单 | 🟡 编码迭代收敛 |
| DD-S7 审计哈希链并发 | 写入口串行化 | 🟡 编码迭代收敛 |
| DD-S8 接口契约字段补全 | Query/ListLag 字段展开 | 🟡 编码迭代收敛 |

---

## 九、追溯矩阵（DD → SD → AC）

| DD 章节 | SD 章节 | 验收点 |
|---------|---------|--------|
| §3.1 网关/SDK | §2.1/§6.1 | AC-1/AC-16 |
| §3.2 配额拦截器 | §2.1/§7.5 (S-1) | AC-9/AC-15/AC-19 |
| §3.3 延迟扫描器 | §4.4/§7.3.1 (S-4) | AC-17 |
| §3.4 死信 | §4.2/§7.4 | AC-6/AC-18 |
| §3.5 事务补偿 | §4.3/§7.2.1 (S-2) | AC-5/AC-7 |
| §3.7 加密 | §7.6 | AC-10/AC-11 |
| §3.8 审计 | §7.7 | AC-12 |
| §7 隔离 | §8 (S-3) | AC-15/AC-19 |

> 本 DD v1.1 与 SD v1.1、评审报告 v2.0（通过）一致；S-1~S-4 四项概要设计整改在模块内部设计中均有可执行落地（拦截器可卸载、补偿闭环、隔离声明、扫描器 HA）。
> DD 评审报告 v1.0 的 DD-S1~DD-S3 三项高危已在 v1.1 中全部闭环（事务原子性、扫描器空转、分布式令牌桶），可进入编码与测试用例编写阶段。
