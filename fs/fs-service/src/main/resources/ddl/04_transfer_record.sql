-- ============================================================
-- FS 统一文件传输平台 DDL
-- 文件：04_transfer_record.sql —— 传输记录表（FS 详设 §5.1.4）
-- ============================================================

CREATE TABLE IF NOT EXISTS `fs_transfer_record` (
    `record_id`        VARCHAR(64)   NOT NULL COMMENT '传输记录ID',
    `task_id`          VARCHAR(64)   NOT NULL COMMENT '关联任务',
    `idempotency_key`  VARCHAR(512)  NOT NULL COMMENT '幂等键（与任务同）',
    `status`           VARCHAR(32)   NOT NULL DEFAULT 'Pending' COMMENT '记录状态',
    `result`           VARCHAR(1024) NULL COMMENT '结果（Success 时填充）',
    `fail_reason`      VARCHAR(1024) NULL COMMENT '失败原因',
    `finish_time`      DATETIME      NULL COMMENT '完成时间',
    `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`record_id`),
    UNIQUE KEY `uk_idempotency_key` (`idempotency_key`),
    KEY `idx_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='传输记录表';
