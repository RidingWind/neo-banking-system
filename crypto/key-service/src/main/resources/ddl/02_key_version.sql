-- 详设 §8.2 key_version
-- 密钥版本
CREATE TABLE IF NOT EXISTS key_version (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='密钥版本';
