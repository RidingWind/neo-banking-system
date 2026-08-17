-- ============================================================
-- FS 统一文件传输平台 DDL
-- 文件：07_audit_record.sql —— 审计记录表（FS 详设 §5.2）
-- 含三层防篡改：哈希链（prev_hash）+ 独立 WORM + SM2 批签名
-- ============================================================

CREATE TABLE IF NOT EXISTS `fs_audit_record` (
    `audit_id`         BIGINT        NOT NULL COMMENT '审计记录ID',
    `seq_no`           BIGINT        NOT NULL COMMENT '审计 seqNo（StateCenter 单调分配）',
    `action`           VARCHAR(64)   NOT NULL COMMENT '审计动作类型',
    `operator`         VARCHAR(128)  NOT NULL COMMENT '操作者',
    `record_id`        VARCHAR(64)   NULL COMMENT '关联记录ID',
    `task_id`          VARCHAR(64)   NULL COMMENT '关联任务ID',
    `payload`          TEXT          NULL COMMENT '审计内容摘要（JSON）',
    `prev_hash`        VARCHAR(128)  NULL COMMENT '上一条审计哈希（prev_hash）',
    `chain_hash`       VARCHAR(128)  NOT NULL COMMENT '本条链哈希 = SM3(seqNo||action||operator||recordId||prevHash||payload)',
    `sign_state`       VARCHAR(32)   NOT NULL DEFAULT 'PENDING_SIGN' COMMENT 'SIGNED/PENDING_SIGN',
    `batch_no`         VARCHAR(64)   NULL COMMENT '所属 Merkle 签名批次号',
    `merkle_proof`     TEXT          NULL COMMENT 'Merkle 证明（JSON）',
    `signature`        TEXT          NULL COMMENT '批量 SM2 签名值（Base64）',
    `sign_key_version` INT           NULL COMMENT '签名密钥版本',
    `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`audit_id`),
    UNIQUE KEY `uk_seq_no` (`seq_no`),
    KEY `idx_record` (`record_id`),
    KEY `idx_action` (`action`),
    KEY `idx_sign_state` (`sign_state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='审计记录表';

-- 只读视图（禁止直接改写审计表）：供审计查询只读访问
CREATE OR REPLACE VIEW `v_audit_readonly` AS
SELECT `audit_id`, `seq_no`, `action`, `operator`, `record_id`, `task_id`,
       `prev_hash`, `chain_hash`, `sign_state`, `batch_no`, `signature`, `create_time`
FROM `fs_audit_record`
WITH CHECK OPTION;
