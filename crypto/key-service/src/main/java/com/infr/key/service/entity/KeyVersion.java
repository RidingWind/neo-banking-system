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
 * 密钥版本（详设 §8.2 key_version）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("key_version")
public class KeyVersion {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String keyId;
    private Integer keyVersion;
    private String keyStatus;     // Active/Rotating/Archived/Destroyed
    private LocalDateTime activatedAt;
    private LocalDateTime archivedAt;
    private String envelopeRef;   // 密文信封引用（密钥本体在 HSM）
    private Long dependentCipherCount;  // 依赖密文计数（销毁检测）

    /** HSM 内的密钥句柄（不落库，仅内存传递） */
    private transient String hsmKeyHandle;
}
