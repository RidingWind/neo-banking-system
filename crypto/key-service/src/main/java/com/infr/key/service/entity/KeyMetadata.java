package com.infr.key.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 密钥元数据（详设 §8.1 key_metadata）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("key_metadata")
public class KeyMetadata {

    @TableId(type = IdType.INPUT)
    private String keyId;

    private String domain;
    private String algorithm;
    private String purpose;       // encryption/signing/authentication
    private String status;        // Active/Rotating/Archived/Destroyed
    private String keyType;       // RK/KEK/DEK/SignKey/AuditKey
    private String kekId;         // 保护本密钥的 KEK
    private Integer validDays;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
