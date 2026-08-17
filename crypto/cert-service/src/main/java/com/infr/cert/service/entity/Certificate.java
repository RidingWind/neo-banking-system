package com.infr.cert.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 证书实体（详设 §8.3 certificate 表）
 * <p>
 * 证书类型：TLS / TLCP / audit-sign / CA。
 * 状态机：Active → Renewing → Revoked / Expired / Archived。
 * 密钥对在 HSM 内生成，私钥永不出 HSM，本表仅存证书主体与公钥信息。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("certificate")
public class Certificate {

    @TableId(type = IdType.INPUT)
    private String certId;

    /** 证书序列号 */
    private String certSn;

    /** 证书主体 DN */
    private String subject;

    /** 签发者 DN */
    private String issuer;

    /** 签名算法：SM2/SM3/SM4/RSA */
    private String algorithm;

    /** 证书类型：TLS / TLCP / audit-sign / CA */
    private String type;

    /** 生效时间 */
    private LocalDateTime validFrom;

    /** 失效时间 */
    private LocalDateTime validTo;

    /** 证书状态：Active / Renewing / Revoked / Expired / Archived */
    private String status;

    /** CRL 分发点 */
    private String crlDistribution;

    /** OCSP 响应地址 */
    private String ocspUrl;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
