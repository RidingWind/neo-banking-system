# 架构设计

## 一、整体架构

```
┌─────────────────────────────────────────────────────────────┐
│                    APISIX 网关（TLS 1.3 / TLCP 双证书）       │
└────────────┬────────────────────────────────────┬───────────┘
             │                                    │
   ┌─────────▼─────────┐              ┌──────────▼──────────┐
   │   CRYPTO 平台      │              │      FS 平台         │
   │  (INFR-01)         │◄──加密/签名──│    (INFR-02)         │
   │                    │              │                      │
   │  crypto-service    │              │  API Gateway         │
   │  key-service       │              │  Scheduler           │
   │  cert-service      │              │  Transfer Engine     │
   │  compliance        │              │  AuditService        │
   │  audit-sign-service│              │  VirusScan Worker    │
   │  four-power-control│              │  Reconciliation      │
   │  crypto-ops        │              │  Lifecycle           │
   └───┬───┬───┬───┬────┘              └──┬───┬───┬───┬──────┘
       │   │   │   │                       │   │   │   │
       ▼   ▼   ▼   ▼                       ▼   ▼   ▼   ▼
     HSM  DB  WORM Redis               StateCenter Kafka DB WORM
```

## 二、模块依赖关系

### CRYPTO 内部依赖
```
crypto-api (proto契约)
    ▲
    │
crypto-common (公共库: 错误码/信封/HSM/审计SDK)
    ▲
    │
crypto-sdk ──crypto-api
    │
    ▼
crypto-service ──crypto-common, crypto-api
key-service    ──crypto-common, crypto-api
cert-service   ──crypto-common, crypto-api
compliance     ──crypto-common, crypto-api
audit-sign-service    ──crypto-common, crypto-api
four-power-control    ──crypto-common, crypto-api
crypto-ops     ──crypto-common, crypto-api
```

### FS 内部依赖
```
fs-api (REST DTO)
    ▲
    │
fs-common (公共库: 错误码/幂等/Merkle/哈希链/CryptoClient)
    ▲
    │
fs-sdk ──fs-api
    │
    ▼
fs-service ──fs-common, fs-api
    │
    └──→ CRYPTO (经 gRPC 调用 crypto-service / audit-sign-service)
```

### 跨系统依赖
FS → CRYPTO 调用契约（FS 详设 §3.2）：
- `POST /kms/v1/transit/encrypt` — 传输/静态加密
- `POST /kms/v1/transit/decrypt` — 解密
- `POST /kms/v1/sm2/sign` — 文件签名 + 审计签名（同一端点，key_id 区分用途）

## 三、数据流

### CRYPTO 加密流程
```
调用方 → APISIX → crypto-service
  → ① 参数校验（algorithm/mode 合法、mode != ECB）
  → ② 权限校验（IAM 凭据）
  → ③ 白名单校验（algorithm-purpose 组合）
  → ④ key-service.getActiveKeyContext(keyId) → KeyContext(wrapped_dek, kek_id)
  → ⑤ HSM: unwrap DEK → encrypt(plaintext, IV, AAD) → 包装 DEK 回缓存
  → ⑥ 组装 CiphertextEnvelope（magic+keyId+version+algo+mode+IV+ ciphertext+authTag）
  → ⑦ 审计埋点（op=encrypt）
  → 返回 Envelope
```

### FS 上传流程
```
SDK.upload(req)
  → idemKey = normalize(req)
  → POST /task (带 idemKey)
    → UNIQUE 索引查重 → 命中返回 409 DUPLICATE → SDK 终态解包/轮询
    → 未命中 → 创建 TransferTask, status=Pending
  → 分片上传 POST /file/chunk（断点续传，StateCenter 位点）
  → 全部分片成功 → Verifying → Success
  → 审计链写入 + Merkle 批签名（异步）
```

## 四、关键机制

| 机制 | 归属 | 设计文档 |
|------|------|----------|
| 密文信封编解码 | CRYPTO crypto-common | §8.6 |
| HSM 适配层 | CRYPTO crypto-common | §2.4, D-2 |
| Nonce 唯一性 | CRYPTO crypto-common | §2.4, D-2 |
| 密钥状态机 | CRYPTO key-service | §3.3 |
| DEK 缓存 | CRYPTO key-service | §2.4, D-4 |
| 审计哈希链 | CRYPTO crypto-common / FS fs-common | CRYPTO §5.2 / FS §4.3 |
| Merkle 批签名 | FS fs-common | FS §4.3 |
| 四权 RBAC | CRYPTO four-power-control / FS security | CRYPTO §7 / FS §6.1 |
| 幂等归一化 | FS fs-common | FS §4.2 |
| 分片断点续传 | FS transfer | FS §4.1 |
| 对账状态机 | FS recon | FS §4.5 |
| WORM 迁移 | FS lifecycle | FS §6.3 |
