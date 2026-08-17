package com.infr.fs.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 传输记录实体（FS 详设 §5.1.4）
 * <p>
 * 一条传输记录对应一次业务传输（创建任务即生成一条记录，与任务 1:1 初期，
 * 支持后续一对多扩展）。recordId 是幂等解包后返回给客户端的主键。
 */
@Data
@TableName("fs_transfer_record")
public class TransferRecord {

    @TableId(type = IdType.INPUT)
    private String recordId;

    /** 关联任务 */
    private String taskId;

    /** 幂等键（与任务同，UNIQUE） */
    private String idempotencyKey;

    /** 状态：Pending/Transferring/Verifying/Success/Failed/Cancelled/Retrying */
    private String status;

    /** 结果（Success 时填充） */
    private String result;

    /** 失败原因 */
    private String failReason;

    /** 完成时间 */
    private LocalDateTime finishTime;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
