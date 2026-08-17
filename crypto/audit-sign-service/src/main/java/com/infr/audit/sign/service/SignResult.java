package com.infr.audit.sign.service;

import lombok.Builder;
import lombok.Getter;

/**
 * SM2 签名结果
 */
@Getter
@Builder
public class SignResult {

    /** SM2 签名值（DER 编码） */
    private final byte[] signature;

    /** 签名证书序列号 */
    private final String certSn;

    /** SM2 签名 R 分量 */
    private final byte[] r;

    /** SM2 签名 S 分量 */
    private final byte[] s;

    /** 审计引用号（关联审计链块） */
    private final String auditRef;
}
