-- ============================================================
-- FS 统一文件传输平台 DDL
-- 数据库方言：GoldenDB（MySQL 8.x 兼容）
-- 文件：01_transfer_task.sql —— 传输任务表（FS 详设 §5.1.1）
-- ============================================================

CREATE TABLE IF NOT EXISTS `fs_transfer_task` (
    `task_id`            VARCHAR(64)   NOT NULL COMMENT '任务ID',
    `idempotency_key`    VARCHAR(512)  NOT NULL COMMENT '归一化幂等键（UNIQUE）',
    `biz_system`         VARCHAR(64)   NOT NULL COMMENT '业务系统标识',
    `biz_serial_no`      VARCHAR(128)  NOT NULL COMMENT '业务流水号（原样保留）',
    `priority`           TINYINT       NOT NULL DEFAULT 5 COMMENT '优先级 1-10',
    `direction`          VARCHAR(16)   NOT NULL COMMENT 'UPLOAD/DOWNLOAD',
    `channel_id`         VARCHAR(64)   NOT NULL COMMENT '通道ID',
    `org_id`             VARCHAR(64)   NOT NULL COMMENT '机构/客户号',
    `status`             VARCHAR(32)   NOT NULL DEFAULT 'Pending' COMMENT '任务状态',
    `transferred_bytes`  BIGINT        NOT NULL DEFAULT 0 COMMENT '已传输字节',
    `total_bytes`        BIGINT        NOT NULL DEFAULT 0 COMMENT '总字节',
    `chunk_size`         INT           NOT NULL DEFAULT 8388608 COMMENT '分片大小',
    `fail_reason`        VARCHAR(1024) NULL COMMENT '失败原因',
    `retry_count`        INT           NOT NULL DEFAULT 0 COMMENT '重试次数',
    `dup_record_id`      VARCHAR(64)   NULL COMMENT '幂等关联 recordId（409 解包）',
    `create_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `finish_time`        DATETIME      NULL COMMENT '完成时间',
    PRIMARY KEY (`task_id`),
    UNIQUE KEY `uk_idempotency_key` (`idempotency_key`),
    KEY `idx_org_status` (`org_id`, `status`),
    KEY `idx_channel_priority` (`channel_id`, `priority`),
    KEY `idx_biz_serial` (`biz_system`, `biz_serial_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='传输任务表';
