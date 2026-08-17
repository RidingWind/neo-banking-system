package com.infr.fs.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对账记录实体（FS 详设 §5.1.5，对账状态机 Sent/Matched/Mismatch/Timeout）
 */
@Data
@TableName("fs_recon_record")
public class ReconRecord {

    @TableId(type = IdType.INPUT)
    private String reconId;

    /** 关联传输记录 */
    private String recordId;

    /** 回执渠道：SWIFT-FIN / SWIFT-FileAct / CIPS-ISO20022 */
    private String channel;

    /** 回执消息 ID */
    private String receiptMsgId;

    /** 对账状态（§4.5） */
    private String status;

    /** 回执原始内容（Base64） */
    private String receiptRaw;

    /** 解析后的业务字段（JSON） */
    private String receiptFields;

    /** 匹配结果详情 */
    private String matchDetail;

    /** 匹配键（对账匹配用） */
    private String matchKey;

    /** 重试次数 */
    private Integer retryCount;

    /** 发送时间 */
    private LocalDateTime sentTime;

    /** 回执接收时间 */
    private LocalDateTime receiptTime;

    /** 超时判定时间 */
    private LocalDateTime timeoutTime;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
