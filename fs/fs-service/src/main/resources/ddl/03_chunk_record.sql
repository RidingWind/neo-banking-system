-- ============================================================
-- FS 统一文件传输平台 DDL
-- 文件：03_chunk_record.sql —— 分片记录表（FS 详设 §5.1.3）
-- ============================================================

CREATE TABLE IF NOT EXISTS `fs_chunk_record` (
    `chunk_id`       VARCHAR(64)   NOT NULL COMMENT '分片记录ID',
    `file_id`        VARCHAR(64)   NOT NULL COMMENT '所属文件项',
    `task_id`        VARCHAR(64)   NOT NULL COMMENT '所属任务',
    `chunk_no`       INT           NOT NULL COMMENT '分片号（1开始）',
    `size`           BIGINT        NOT NULL COMMENT '分片大小',
    `chunk_hash`     VARCHAR(128)  NULL COMMENT '分片指纹（SM3）',
    `status`         VARCHAR(32)   NOT NULL DEFAULT 'Pending' COMMENT '分片状态',
    `retry_count`    INT           NOT NULL DEFAULT 0 COMMENT '重试次数',
    `storage_path`   VARCHAR(1024) NULL COMMENT '存储位置',
    `bit_set`        TINYINT       NOT NULL DEFAULT 0 COMMENT 'StateCenter 位点已登记',
    `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`chunk_id`),
    UNIQUE KEY `uk_file_chunk` (`file_id`, `chunk_no`),
    KEY `idx_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='分片记录表';
