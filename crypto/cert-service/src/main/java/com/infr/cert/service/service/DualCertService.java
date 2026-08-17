package com.infr.cert.service.service;

import com.infr.cert.service.service.CertServiceImpl.CertType;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 双证书配置服务（详设 §4.3）
 * <p>
 * 为同一业务配置同时签发 TLS 与 TLCP 两套证书：
 * <ul>
 *   <li>TLS：国际标准算法（RSA），面向国际互联互通</li>
 *   <li>TLCP：国密算法（SM2），面向国密合规场景</li>
 * </ul>
 * 两套证书密钥对均在 HSM 内生成，私钥永不出 HSM，各自独立生命周期。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DualCertService {

    private final CertServiceImpl certService;

    /**
     * 为指定业务标识生成 TLS + TLCP 双证书
     *
     * @param profile 业务标识（如域名 / 应用名）
     * @return 生成的 TLS 与 TLCP 证书 ID
     */
    @Transactional
    public DualCertResult configureDualCert(String profile) {
        if (profile == null || profile.isBlank()) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "profile is required");
        }

        // TLS 证书（RSA）
        String tlsCertId = certService.issueCert("csr-" + profile, CertType.TLS.value(), null);

        // TLCP 证书（SM2 国密）
        String tlcpCertId = certService.issueCert("csr-" + profile, CertType.TLCP.value(), null);

        log.info("双证书配置完成: profile={}, tlsCertId={}, tlcpCertId={}", profile, tlsCertId, tlcpCertId);
        return new DualCertResult(profile, tlsCertId, tlcpCertId);
    }

    /**
     * 双证书配置结果（TLS + TLCP 两套）
     */
    public record DualCertResult(String profile, String tlsCertId, String tlcpCertId) {
    }
}
