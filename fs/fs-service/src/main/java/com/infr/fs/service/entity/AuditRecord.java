package com.infr.fs.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计记录实体（FS 详设 §5.2）
 * <p>
 * 三层防篡改：哈希链（prev_hash）+ 独立 WORM 落盘 + SM2 批签名。
 * 链哈希字段 chain_hash 记录前一条审计记录的链式摘要。
 */
@Data
@TableName("fs_audit_record")
public class AuditRecord {

    @TableId(type = IdType.INPUT)
    private Long auditId;

    /** 审计 seqNo（StateCenter 单调分配） */
    private Long seqNo;

    /** 审计动作类型：CREATE_TASK/CHUNK_UPLOAD/VERIFY/MERGE/SIGN/RECON/CANCEL/SEAL */
    private String action;

    /** 操作者 */
    private String operator;

    /** 关联记录 ID */
    private String recordId;

    /** 关联任务 ID */
    private String taskId;

    /** 审计内容摘要（JSON） */
    private String payload;

    /** 审计链上一条哈希（prev_hash） */
    private String prevHash;

    /** 本条审计记录哈希 = SM3(seqNo || action || operator || recordId || prevHash || payload) */
    private String chainHash;

    /** 签名状态：SIGNED / PENDING_SIGN（A-3 降级） */
    private String signState;

    /** 所属签名批次号（Merkle 批签名） */
    private String batchNo;

    /** Merkle 证明（JSON） */
    private String merkleProof;

    /** 批量签名 SM2 签名值（Base64） */
    private String signature;

    /** 签名密钥版本 */
    private Integer signKeyVersion;

    private LocalDateTime createTime;
}
