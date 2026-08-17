package com.infr.cert.service.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.infr.cert.service.entity.Certificate;
import com.infr.cert.service.mapper.CertificateMapper;
import com.infr.cert.service.service.CertStateMachine.CertStatus;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.hsm.HsmGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 证书管理服务核心实现（详设 §4.2）
 * <p>
 * 职责：证书签发（CSR 处理）、轮换、吊销、双通道验证（CRL + OCSP）、到期提醒。
 * 密钥对在 HSM 内生成，私钥永不出 HSM；本服务仅管理证书主体与生命周期状态。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CertServiceImpl {

    private final CertificateMapper certificateMapper;
    private final HsmGateway hsmGateway;
    private final CrlOcspService crlOcspService;

    /**
     * 证书类型（详设 §4.1）
     */
    public enum CertType {
        TLS("TLS"),
        TLCP("TLCP"),
        AUDIT_SIGN("audit-sign"),
        CA("CA");

        private final String value;

        CertType(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }

        public static CertType from(String value) {
            for (CertType t : values()) {
                if (t.value.equalsIgnoreCase(value)) {
                    return t;
                }
            }
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "unknown cert type: " + value);
        }
    }

    /**
     * 签发证书（详设 §4.2.1）
     * <p>
     * ① 校验 CSR 与类型
     * ② HSM.generateKey 生成密钥对（私钥永不出 HSM），返回公钥句柄/句柄
     * ③ 计算有效期（按类型轮换周期）
     * ④ 写入 certificate 表（Active）
     *
     * @param csr      证书签名请求（DER 编码，本实现存句柄引用简化处理）
     * @param type     证书类型
     * @param validity 期望有效期（天），null 时按类型默认
     * @return 签发的证书 ID
     */
    @Transactional
    public String issueCert(String csr, String type, Integer validity) {
        if (csr == null || csr.isBlank()) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "csr is required");
        }
        CertType certType = CertType.from(type);

        // ① HSM 生成密钥对（私钥不出 HSM，仅返回 HSM 内句柄）
        String keyAlgorithm = resolveAlgorithm(certType);
        String hsmKeyHandle = hsmGateway.generateKey(keyAlgorithm, "CertKey");

        // ② 计算有效期（按类型默认轮换周期）
        int days = (validity != null && validity > 0) ? validity : defaultValidity(certType);
        LocalDateTime validFrom = LocalDateTime.now();
        LocalDateTime validTo = validFrom.plusDays(days);

        // ③ 生成证书主体（简化：CSR 中提取或生成序列号）
        String certId = UUID.randomUUID().toString().replace("-", "");
        String certSn = buildSerialNumber(certId);

        Certificate cert = Certificate.builder()
                .certId(certId)
                .certSn(certSn)
                .subject("CN=" + subjectFromCsr(csr))
                .issuer("CN=INFR-CA")
                .algorithm(keyAlgorithm)
                .type(certType.value())
                .validFrom(validFrom)
                .validTo(validTo)
                .status(CertStatus.ACTIVE.value())
                .crlDistribution(crlOcspService.defaultCrlDistribution(certType))
                .ocspUrl(crlOcspService.defaultOcspUrl(certType))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        certificateMapper.insert(cert);

        log.info("证书签发成功: certId={}, certSn={}, type={}, algorithm={}, validFrom={}, validTo={}, hsmHandle={}",
                certId, certSn, type, keyAlgorithm, validFrom, validTo, hsmKeyHandle);

        return certId;
    }

    /**
     * 轮换证书（详设 §4.2.2）
     * <p>
     * ① 校验原证书为 Active
     * ② 状态机校验 Active → Renewing
     * ③ 走 issueCert 签发新证书（Active），旧证书进入 Renewing 宽限期
     */
    @Transactional
    public String renewCert(String certId) {
        Certificate cert = getCertificate(certId);

        // 仅 Active 可轮换
        CertStatus current = CertStatus.from(cert.getStatus());
        if (!CertStateMachine.canIssue(current)) {
            throw new CryptoException(ErrorCode.KEY_INACTIVE,
                    "only Active cert can be renewed, current=" + cert.getStatus());
        }

        // 状态机校验：Active → Renewing
        CertStateMachine.validateTransition(current, CertStatus.RENEWING);
        cert.setStatus(CertStatus.RENEWING.value());
        cert.setUpdatedAt(LocalDateTime.now());
        certificateMapper.updateById(cert);

        // 签发新证书（沿用同一类型与算法）
        String newCertId = issueCert(cert.getCertSn() + "-renew", cert.getType(), null);

        log.info("证书轮换成功: oldCertId={}, newCertId={}, type={}", certId, newCertId, cert.getType());
        return newCertId;
    }

    /**
     * 吊销证书（详设 §4.2.3）
     * <p>
     * ① 校验状态可吊销
     * ② 双通道验证（CRL + OCSP）置为吊销
     * ③ 状态机校验 → Revoked
     */
    @Transactional
    public void revokeCert(String certId, String reason) {
        Certificate cert = getCertificate(certId);
        CertStatus current = CertStatus.from(cert.getStatus());

        if (!CertStateMachine.canRevoke(current)) {
            throw new CryptoException(ErrorCode.KEY_DESTROYED,
                    "cert cannot be revoked in status: " + cert.getStatus());
        }

        CertStateMachine.validateTransition(current, CertStatus.REVOKED);

        // 双通道验证：将证书在 CRL 中登记吊销、OCSP 置为 revoked
        crlOcspService.revoke(cert, reason);

        cert.setStatus(CertStatus.REVOKED.value());
        cert.setUpdatedAt(LocalDateTime.now());
        certificateMapper.updateById(cert);

        log.info("证书吊销成功: certId={}, certSn={}, reason={}", certId, cert.getCertSn(), reason);
    }

    /**
     * 验证证书（详设 §4.1：CRL + OCSP 双通道）
     * <p>
     * ① 状态机校验：仅 Active / Renewing 可在线验证
     * ② 时间有效性校验（validFrom ≤ now ≤ validTo）
     * ③ CRL + OCSP 双通道验证
     */
    public boolean verifyCert(String certId) {
        Certificate cert = getCertificate(certId);
        CertStatus status = CertStatus.from(cert.getStatus());

        // 已吊销/过期/归档拒绝验证
        if (!CertStateMachine.canIssue(status) && status != CertStatus.RENEWING) {
            return false;
        }

        // 时间有效性
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(cert.getValidFrom()) || now.isAfter(cert.getValidTo())) {
            log.info("证书时间过期/未生效: certId={}, validFrom={}, validTo={}", certId, cert.getValidFrom(), cert.getValidTo());
            return false;
        }

        // CRL + OCSP 双通道验证
        boolean crlOk = crlOcspService.verifyCrl(cert);
        boolean ocspOk = crlOcspService.verifyOcsp(cert);

        return crlOk && ocspOk;
    }

    /**
     * 按 ID 获取证书，不存在抛异常
     */
    public Certificate getCertificate(String certId) {
        Certificate cert = certificateMapper.selectById(certId);
        if (cert == null) {
            throw new CryptoException(ErrorCode.KEY_NOT_FOUND, "cert not found: " + certId);
        }
        return cert;
    }

    /**
     * 按序列号查询证书
     */
    public Certificate getBySerialNumber(String certSn) {
        return certificateMapper.selectOne(
                new LambdaQueryWrapper<Certificate>()
                        .eq(Certificate::getCertSn, certSn));
    }

    private int defaultValidity(CertType type) {
        return switch (type) {
            case TLS, TLCP -> 730;       // 2 年轮换
            case AUDIT_SIGN -> 365;      // 365 天轮换
            case CA -> 3650;             // CA 长周期（10 年）
        };
    }

    private String resolveAlgorithm(CertType type) {
        return switch (type) {
            case TLCP -> "SM2";          // 国密 TLCP 使用 SM2
            default -> "RSA";            // TLS / audit-sign / CA 默认 RSA
        };
    }

    private String buildSerialNumber(String certId) {
        // 简单序列号：时间戳 + 随机后缀
        return Long.toHexString(System.currentTimeMillis()) + "-" + certId.substring(0, 8);
    }

    private String subjectFromCsr(String csr) {
        // 简化：从 CSR 提取 common name，生产应解析 DER 结构
        return "service-" + Integer.toHexString(csr.hashCode());
    }
}
