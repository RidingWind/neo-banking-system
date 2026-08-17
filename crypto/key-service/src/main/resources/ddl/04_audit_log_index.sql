-- 详设 §8.4 audit_log_index
-- 审计检索索引（主体存 WORM，DDL 仅供检索视图）
-- 审计日志实体写入独立 WORM 平台（MinIO Object Lock），DB 侧仅存检索索引/视图
CREATE TABLE IF NOT EXISTS audit_log_index (
  log_id      VARCHAR(64) PRIMARY KEY,
  op_type     VARCHAR(32) NOT NULL,
  key_id      VARCHAR(64),
  key_version INT,
  caller      VARCHAR(64),
  algorithm   VARCHAR(32),
  mode        VARCHAR(16),
  result      ENUM('success','failure') NOT NULL,
  cost_ms     BIGINT,
  prev_hash   CHAR(64),
  signature   TEXT,
  cert_sn     VARCHAR(64),
  created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_op (op_type, created_at),
  KEY idx_key (key_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审计检索索引（主体存WORM）';

-- 注意：审计主体写入 WORM（只追加、Object Lock WRITE_ONCE_READ_MANY）
-- DB 侧 audit_log_index 仅提供检索视图，禁止 DELETE/DROP 高权
