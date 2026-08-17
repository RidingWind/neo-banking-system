-- 详设 §8.3 certificate
-- 证书管理表（GoldenDB / MySQL 兼容方言）
CREATE TABLE IF NOT EXISTS certificate (
  cert_id         VARCHAR(64)  NOT NULL PRIMARY KEY,
  cert_sn         VARCHAR(128) NOT NULL COMMENT '证书序列号',
  subject         VARCHAR(255) NOT NULL COMMENT '证书主体 DN',
  issuer          VARCHAR(255) NOT NULL COMMENT '签发者 DN',
  algorithm       VARCHAR(32)  NOT NULL COMMENT '签名算法：SM2/SM3/RSA',
  type            ENUM('TLS','TLCP','audit-sign','CA') NOT NULL COMMENT '证书类型',
  valid_from      DATETIME     NOT NULL COMMENT '生效时间',
  valid_to        DATETIME     NOT NULL COMMENT '失效时间',
  status          ENUM('Active','Renewing','Revoked','Expired','Archived') NOT NULL DEFAULT 'Active',
  crl_distribution VARCHAR(512) COMMENT 'CRL 分发点',
  ocsp_url        VARCHAR(512) COMMENT 'OCSP 响应地址',
  created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_cert_sn (cert_sn),
  KEY idx_type (type),
  KEY idx_status (status),
  KEY idx_valid_to (valid_to),
  KEY idx_subject (subject)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='证书管理';
