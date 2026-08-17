package com.infr.fs.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分片记录实体（FS 详设 §5.1.3，分片级状态机）
 */
@Data
@TableName("fs_chunk_record")
public class ChunkRecord {

    @TableId(type = IdType.INPUT)
    private String chunkId;

    /** 所属文件项 */
    private String fileId;

    /** 所属任务 */
    private String taskId;

    /** 分片号（从 1 开始） */
    private Integer chunkNo;

    /** 分片大小 */
    private Long size;

    /** 分片明文指纹（SM3） */
    private String chunkHash;

    /** 分片状态（§4.1）：Pending/Uploading/Done/Merging/Failed */
    private String status;

    /** 上传重试次数 */
    private Integer retryCount;

    /** 存储位置 */
    private String storagePath;

    /** 位点：StateCenter 已登记 */
    private Boolean bitSet;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
