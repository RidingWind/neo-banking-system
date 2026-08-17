package com.infr.crypto.ops.controller;

import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.ops.common.ApiResult;
import com.infr.crypto.ops.dto.CertDetail;
import com.infr.crypto.ops.dto.IssueCertRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 证书管理控制器（详设 §9.1 证书管理接口）。
 * <p>
 * 提供证书签发、续期、吊销、查询等运维操作。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/certs")
@RequiredArgsConstructor
public class CertController {

    // 内存占位存储，后续替换为调用 cert-service
    private final Map<String, CertDetail> certStore = new ConcurrentHashMap<>();
    private final AtomicInteger idSeq = new AtomicInteger(0);

    /**
     * 签发证书（详设 §9.1 POST /api/v1/certs）。
     * <p>
     * 支持双证书（签名+加密），由 cert-service 调用 HSM 生成密钥对并签发 X.509。
     *
     * @param request 签发请求
     * @return 统一响应，data 为 {@link CertDetail}
     */
    @PostMapping
    public ApiResult<CertDetail> issueCert(@RequestBody IssueCertRequest request) {
        String certId = "cert-" + idSeq.incrementAndGet();
        Instant now = Instant.now();
        CertDetail detail = CertDetail.builder()
                .certId(certId)
                .commonName(request.getCommonName())
                .purpose(request.getPurpose())
                .algorithm(request.getAlgorithm())
                .issuer("CN=Crypto-CA")
                .serialNumber(String.valueOf(System.currentTimeMillis()))
                .status("VALID")
                .notBefore(now)
                .notAfter(now.plusSeconds(request.getValidityDays() * 86400L))
                .keyId(request.getKeyId())
                .build();
        certStore.put(certId, detail);
        log.info("签发证书: certId={}, cn={}", certId, request.getCommonName());
        return ApiResult.ok(detail);
    }

    /**
     * 续期证书（详设 §9.1 POST /api/v1/certs/{certId}/renew）。
     * <p>
     * 在证书过期前续期，生成新证书并保持同一主体。
     *
     * @param certId 证书 ID
     * @return 统一响应，data 为续期后的 {@link CertDetail}
     */
    @PostMapping("/{certId}/renew")
    public ApiResult<CertDetail> renewCert(@PathVariable String certId) {
        log.info("证书续期: certId={}", certId);
        CertDetail existing = certStore.get(certId);
        if (existing == null) {
            return ApiResult.error(ErrorCode.KEY_NOT_FOUND, "certId=" + certId);
        }
        Instant now = Instant.now();
        CertDetail renewed = existing.toBuilder()
                .notBefore(now)
                .notAfter(now.plusSeconds(365 * 86400L))
                .status("VALID")
                .build();
        certStore.put(certId, renewed);
        return ApiResult.ok(renewed);
    }

    /**
     * 吊销证书（详设 §9.1 POST /api/v1/certs/{certId}/revoke）。
     * <p>
     * 将证书状态置为 REVOKED，加入 CRL，需审批流程。
     *
     * @param certId 证书 ID
     * @return 统一响应
     */
    @PostMapping("/{certId}/revoke")
    public ApiResult<Void> revokeCert(@PathVariable String certId) {
        log.info("证书吊销: certId={}", certId);
        CertDetail existing = certStore.get(certId);
        if (existing == null) {
            return ApiResult.error(ErrorCode.KEY_NOT_FOUND, "certId=" + certId);
        }
        CertDetail revoked = existing.toBuilder()
                .status("REVOKED")
                .build();
        certStore.put(certId, revoked);
        return ApiResult.ok();
    }

    /**
     * 查询证书详情（详设 §9.1 GET /api/v1/certs/{certId}）。
     *
     * @param certId 证书 ID
     * @return 统一响应，data 为 {@link CertDetail}
     */
    @GetMapping("/{certId}")
    public ApiResult<CertDetail> getCert(@PathVariable String certId) {
        CertDetail detail = certStore.get(certId);
        if (detail == null) {
            return ApiResult.error(ErrorCode.KEY_NOT_FOUND, "certId=" + certId);
        }
        return ApiResult.ok(detail);
    }
}
