package com.infr.cert.service.service;

import com.infr.cert.service.entity.Certificate;
import com.infr.cert.service.service.CertServiceImpl.CertType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CRL + OCSP 双通道验证服务（详设 §4.1）
 * <p>
 * 证书有效性双通道校验：
 * <ul>
 *   <li>CRL（证书吊销列表）：离线、批量、异步分发，覆盖所有已吊销证书</li>
 *   <li>OCSP（在线证书状态协议）：实时、单证书查询，响应时延低</li>
 * </ul>
 * 验证通过需双通道同时通过（两通道一致）才认为证书有效。
 */
@Slf4j
@Service
public class CrlOcspService {

    /** 吊销登记：certSn → (吊销时间, 原因) */
    private final Map<String, RevokedEntry> crlRevoked = new ConcurrentHashMap<>();
    /** OCSP 在线状态：certSn → 是否已吊销 */
    private final Map<String, Boolean> ocspStatus = new ConcurrentHashMap<>();

    /**
     * 证书类型对应的 CRL 分发点 / OCSP 地址（生产应取自 CA 签发配置）
     */
    public String defaultCrlDistribution(CertType type) {
        return "http://ca.infr.local/crl/" + type.value().toLowerCase() + ".crl";
    }

    public String defaultOcspUrl(CertType type) {
        return "http://ocsp.infr.local/" + type.value().toLowerCase();
    }

    /**
     * 吊销登记：CRL 写入吊销列表，OCSP 置为 revoked
     */
    public void revoke(Certificate cert, String reason) {
        String certSn = cert.getCertSn();
        crlRevoked.put(certSn, new RevokedEntry(LocalDateTime.now(), reason));
        ocspStatus.put(certSn, true);
        log.info("CRL/OCSP 吊销登记完成: certSn={}, reason={}", certSn, reason);
    }

    /**
     * CRL 通道验证：查询证书是否在吊销列表中
     */
    public boolean verifyCrl(Certificate cert) {
        RevokedEntry entry = crlRevoked.get(cert.getCertSn());
        boolean valid = entry == null;
        if (!valid) {
            log.warn("CRL 校验未通过: certSn={}, revokedAt={}, reason={}",
                    cert.getCertSn(), entry.revokedAt(), entry.reason());
        }
        return valid;
    }

    /**
     * OCSP 通道验证：实时查询证书状态
     */
    public boolean verifyOcsp(Certificate cert) {
        Boolean revoked = ocspStatus.get(cert.getCertSn());
        boolean valid = revoked == null || !revoked;
        if (!valid) {
            log.warn("OCSP 校验未通过: certSn={}", cert.getCertSn());
        }
        return valid;
    }

    /**
     * 双通道验证：CRL 与 OCSP 同时通过才算有效
     */
    public boolean verify(Certificate cert) {
        return verifyCrl(cert) && verifyOcsp(cert);
    }

    private record RevokedEntry(LocalDateTime revokedAt, String reason) {
    }
}
