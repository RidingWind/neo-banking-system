-- 详设 §8.1 key_metadata
-- 密钥元数据（GoldenDB / MySQL 兼容方言）
CREATE TABLE IF NOT EXISTS key_metadata (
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
  KEY idx_domain (domain),
  KEY idx_purpose (purpose)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='密钥元数据';
