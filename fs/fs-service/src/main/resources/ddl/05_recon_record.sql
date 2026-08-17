-- ============================================================
-- FS 统一文件传输平台 DDL
-- 文件：05_recon_record.sql —— 对账记录表（FS 详设 §5.1.5）
-- ============================================================

CREATE TABLE IF NOT EXISTS `fs_recon_record` (
    `recon_id`        VARCHAR(64)   NOT NULL COMMENT '对账记录ID',
    `record_id`       VARCHAR(64)   NOT NULL COMMENT '关联传输记录',
    `channel`         VARCHAR(32)   NOT NULL COMMENT '回执渠道 SWIFT-FIN/SWIFT-FileAct/CIPS-ISO20022',
    `receipt_msg_id`  VARCHAR(128)  NULL COMMENT '回执消息ID',
    `status`          VARCHAR(32)   NOT NULL DEFAULT 'Sent' COMMENT '对账状态',
    `receipt_raw`     TEXT          NULL COMMENT '回执原始内容（Base64）',
    `receipt_fields`  TEXT          NULL COMMENT '解析业务字段（JSON）',
    `match_detail`    VARCHAR(1024) NULL COMMENT '匹配结果详情',
    `match_key`       VARCHAR(256)  NULL COMMENT '匹配键',
    `retry_count`     INT           NOT NULL DEFAULT 0 COMMENT '重试次数',
    `sent_time`       DATETIME      NULL COMMENT '发送时间',
    `receipt_time`    DATETIME      NULL COMMENT '回执接收时间',
    `timeout_time`    DATETIME      NULL COMMENT '超时判定时间',
    `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`recon_id`),
    KEY `idx_record` (`record_id`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='对账记录表';
