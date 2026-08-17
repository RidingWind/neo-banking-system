package com.infr.fs.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对端通道实体（FS 详设 §5.1.6）
 */
@Data
@TableName("fs_peer_channel")
public class PeerChannel {

    @TableId(type = IdType.INPUT)
    private String channelId;

    /** 通道名称 */
    private String channelName;

    /** 通道类型：SWIFT / CIPS / INTERNAL */
    private String channelType;

    /** 对端机构标识 */
    private String peerOrgId;

    /** 传输协议：SFTP / HTTPS / MQ / AS2 */
    private String protocol;

    /** 传输方向支持：UPLOAD / DOWNLOAD / BIDIRECTIONAL */
    private String direction;

    /** 优先级默认值 */
    private Integer defaultPriority;

    /** 配额：单机构单通道并发上限 */
    private Integer quota;

    /** 状态：Enabled / Disabled */
    private String status;

    /** 通道配置 JSON */
    private String config;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
