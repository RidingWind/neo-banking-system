-- ============================================================
-- FS 统一文件传输平台 DDL
-- 文件：02_file_item.sql —— 文件项表（FS 详设 §5.1.2）
-- ============================================================

CREATE TABLE IF NOT EXISTS `fs_file_item` (
    `file_id`            VARCHAR(64)   NOT NULL COMMENT '文件项ID',
    `task_id`            VARCHAR(64)   NOT NULL COMMENT '所属任务',
    `file_name`          VARCHAR(255)  NOT NULL COMMENT '文件名',
    `file_path`          VARCHAR(1024) NOT NULL COMMENT '源路径',
    `target_path`        VARCHAR(1024) NOT NULL COMMENT '目标路径',
    `size`               BIGINT        NOT NULL DEFAULT 0 COMMENT '文件大小',
    `chunk_count`        INT           NOT NULL DEFAULT 0 COMMENT '分片总数',
    `chunk_size`         INT           NOT NULL DEFAULT 8388608 COMMENT '分片大小',
    `hash_algorithm`     VARCHAR(16)   NOT NULL DEFAULT 'SM3' COMMENT '指纹算法',
    `file_hash`          VARCHAR(128)  NULL COMMENT '文件哈希',
    `dek_ref`            VARCHAR(256)  NULL COMMENT '密文引用（CRYPTO）',
    `status`             VARCHAR(32)   NOT NULL DEFAULT 'Pending' COMMENT '文件状态',
    `scan_status`        VARCHAR(32)   NOT NULL DEFAULT 'Pending' COMMENT '病毒扫描状态',
    `uploaded_chunks`    INT           NOT NULL DEFAULT 0 COMMENT '已上传分片数',
    `transferred_bytes`  BIGINT        NOT NULL DEFAULT 0 COMMENT '已传输字节',
    `storage_path`       VARCHAR(1024) NULL COMMENT '存储位置',
    `create_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`file_id`),
    KEY `idx_task` (`task_id`),
    KEY `idx_scan_status` (`scan_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='文件项表';
