package com.infr.fs.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件项实体（FS 详设 §5.1.2）
 */
@Data
@TableName("fs_file_item")
public class FileItem {

    @TableId(type = IdType.INPUT)
    private String fileId;

    /** 所属任务 */
    private String taskId;

    /** 文件名 */
    private String fileName;

    /** 源路径 */
    private String filePath;

    /** 目标路径 */
    private String targetPath;

    /** 文件大小 */
    private Long size;

    /** 分片总数 */
    private Integer chunkCount;

    /** 分片大小 */
    private Integer chunkSize;

    /** 指纹算法：SM3 / SHA-256 */
    private String hashAlgorithm;

    /** 文件哈希（明文侧指纹） */
    private String fileHash;

    /** 密文引用（CRYPTO 传输加密信封） */
    private String dekRef;

    /** 状态：Pending/Transferring/Verifying/Clean/Infected/Success/Failed */
    private String status;

    /** 病毒扫描状态：Pending/Scanning/Clean/Infected */
    private String scanStatus;

    /** 已上传分片数 */
    private Integer uploadedChunks;

    /** 已传输字节 */
    private Long transferredBytes;

    /** 存储位置（对象存储路径） */
    private String storagePath;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
