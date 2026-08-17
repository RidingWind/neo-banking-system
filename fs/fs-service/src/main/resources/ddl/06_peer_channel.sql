-- ============================================================
-- FS 统一文件传输平台 DDL
-- 文件：06_peer_channel.sql —— 对端通道表（FS 详设 §5.1.6）
-- ============================================================

CREATE TABLE IF NOT EXISTS `fs_peer_channel` (
    `channel_id`       VARCHAR(64)   NOT NULL COMMENT '通道ID',
    `channel_name`     VARCHAR(128)  NOT NULL COMMENT '通道名称',
    `channel_type`     VARCHAR(32)   NOT NULL COMMENT 'SWIFT/CIPS/INTERNAL',
    `peer_org_id`      VARCHAR(64)   NOT NULL COMMENT '对端机构标识',
    `protocol`         VARCHAR(16)   NOT NULL COMMENT 'SFTP/HTTPS/MQ/AS2',
    `direction`        VARCHAR(16)   NOT NULL DEFAULT 'BIDIRECTIONAL' COMMENT '传输方向',
    `default_priority` INT           NOT NULL DEFAULT 5 COMMENT '优先级默认值',
    `quota`            INT           NOT NULL DEFAULT 50 COMMENT '单机构并发上限',
    `status`           VARCHAR(16)   NOT NULL DEFAULT 'Enabled' COMMENT 'Enabled/Disabled',
    `config`           TEXT          NULL COMMENT '通道配置JSON',
    `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`channel_id`),
    KEY `idx_peer_org` (`peer_org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='对端通道表';
