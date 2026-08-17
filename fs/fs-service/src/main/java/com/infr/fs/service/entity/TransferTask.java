package com.infr.fs.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 传输任务实体（FS 详设 §5.1.1）
 */
@Data
@TableName("fs_transfer_task")
public class TransferTask {

    @TableId(type = IdType.INPUT)
    private String taskId;

    /** 幂等键（UNIQUE 索引，§4.2） */
    private String idempotencyKey;

    /** 业务系统标识 */
    private String bizSystem;

    /** 业务流水号 */
    private String bizSerialNo;

    /** 优先级 1-10 */
    private Integer priority;

    /** 方向：UPLOAD / DOWNLOAD */
    private String direction;

    /** 通道 ID */
    private String channelId;

    /** 机构/客户号 */
    private String orgId;

    /** 任务状态（§4.1 任务状态机） */
    private String status;

    /** 已传输字节 */
    private Long transferredBytes;

    /** 总字节 */
    private Long totalBytes;

    /** 分片策略：chunkSize 字节 */
    private Integer chunkSize;

    /** 失败原因 */
    private String failReason;

    /** 重试次数 */
    private Integer retryCount;

    /** 幂等命中关联 recordId（409 终态解包） */
    private String dupRecordId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 完成时间 */
    private LocalDateTime finishTime;
}
