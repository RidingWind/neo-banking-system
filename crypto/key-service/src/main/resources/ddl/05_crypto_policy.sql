-- 详设 §8.5 crypto_policy
-- 策略配置（变更走双人审批）
CREATE TABLE IF NOT EXISTS crypto_policy (
  policy_key   VARCHAR(64) PRIMARY KEY,
  policy_value TEXT NOT NULL,
  scope        VARCHAR(64) DEFAULT 'global',
  updated_by   VARCHAR(64),
  updated_at   TIMESTAMP,
  approval_by  VARCHAR(64) COMMENT '双人审批人'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='策略配置（变更走双人审批）';

-- 初始化默认策略（详设 §5.1）
INSERT INTO crypto_policy (policy_key, policy_value, scope) VALUES
  ('algo.whitelist', 'SM2,SM3,SM4,AES-256,SHA-256', 'global'),
  ('purpose.whitelist', 'encryption,signing,authentication', 'global'),
  ('mode.whitelist', 'GCM,CBC', 'global'),
  ('ecb.whitelist', '', 'global'),
  ('ecb.disable_deadline', '6months', 'global'),
  ('rotate.period', '90days', 'global'),
  ('audit.worm.enabled', 'true', 'global'),
  ('dek.cache.ttl', '300s', 'global')
ON DUPLICATE KEY UPDATE policy_key = policy_key;
