package com.infr.fs.common.crypto;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

/**
 * FS→CRYPTO 调用客户端（FS 详设 §3.2）
 * <p>
 * 通过 HTTP 调用 CRYPTO 平台的加密/解密/签名端点。
 * 支持审计签名端点未就绪时的降级模式（A-3）：PENDING_SIGN + 异步补签。
 */
public class CryptoClient {

    private static final Logger log = LoggerFactory.getLogger(CryptoClient.class);

    private final HttpClient httpClient;
    private final String cryptoBaseUrl;
    private final String auditSignKeyId;

    public CryptoClient(String cryptoBaseUrl, String auditSignKeyId) {
        this.cryptoBaseUrl = cryptoBaseUrl.endsWith("/")
                ? cryptoBaseUrl.substring(0, cryptoBaseUrl.length() - 1)
                : cryptoBaseUrl;
        this.auditSignKeyId = auditSignKeyId;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /**
     * 传输/静态加密（§3.2）
     */
    public CryptoContracts.EncryptResponse encrypt(byte[] plaintext, String keyId, Integer keyVersion) {
        CryptoContracts.EncryptRequest req = CryptoContracts.EncryptRequest.builder()
                .plaintext(Base64.getEncoder().encodeToString(plaintext))
                .keyId(keyId)
                .keyVersion(keyVersion)
                .build();
        String resp = doPost(CryptoContracts.ENDPOINT_TRANSIT_ENCRYPT, req);
        return parseResponse(resp, CryptoContracts.EncryptResponse.class);
    }

    /**
     * 解密（§3.2）
     */
    public byte[] decrypt(String ciphertext, String dekRef) {
        CryptoContracts.DecryptRequest req = CryptoContracts.DecryptRequest.builder()
                .ciphertext(ciphertext)
                .dekRef(dekRef)
                .build();
        String resp = doPost(CryptoContracts.ENDPOINT_TRANSIT_DECRYPT, req);
        CryptoContracts.DecryptResponse dto = parseResponse(resp, CryptoContracts.DecryptResponse.class);
        return Base64.getDecoder().decode(dto.getPlaintext());
    }

    /**
     * 文件签名（§3.2）
     */
    public CryptoContracts.Sm2SignResponse fileSign(byte[] messageHash, String keyId) {
        return sm2Sign(messageHash, keyId, null, CryptoContracts.KEY_PURPOSE_FILE_SIGN);
    }

    /**
     * 审计签名（§3.2, A-3）
     * <p>
     * 若 CRYPTO 端点未就绪（KEY_NOT_FOUND / HSM_BUSY / INVALID_KEY_STATE），
     * 启用"链写入 + 待补签"降级模式——返回 null，由调用方置 signState=PENDING_SIGN。
     */
    public CryptoContracts.Sm2SignResponse auditSign(byte[] merkleRootHash, Integer keyVersion) {
        try {
            return sm2Sign(merkleRootHash, auditSignKeyId, keyVersion, CryptoContracts.KEY_PURPOSE_AUDIT_SIGN);
        } catch (FsException e) {
            if (e.getErrorCode() == ErrorCode.KEY_NOT_FOUND
                    || e.getErrorCode() == ErrorCode.HSM_BUSY
                    || e.getErrorCode() == ErrorCode.INVALID_KEY_STATE) {
                log.warn("审计签名端点降级（A-3）：errorCode={}, detail={}, 启用 PENDING_SIGN 模式",
                        e.getErrorCode().code(), e.getDetail());
                return null; // 降级信号
            }
            throw e;
        }
    }

    private CryptoContracts.Sm2SignResponse sm2Sign(byte[] messageHash, String keyId,
                                                     Integer keyVersion, String purpose) {
        CryptoContracts.Sm2SignRequest req = CryptoContracts.Sm2SignRequest.builder()
                .messageHash(Base64.getEncoder().encodeToString(messageHash))
                .keyId(keyId)
                .keyVersion(keyVersion)
                .signAlgorithm("SM2withSM3")
                .build();
        String resp = doPost(CryptoContracts.ENDPOINT_SM2_SIGN, req);
        return parseResponse(resp, CryptoContracts.Sm2SignResponse.class);
    }

    private String doPost(String path, Object body) {
        try {
            String json = toJson(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(java.net.URI.create(cryptoBaseUrl + path))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .timeout(Duration.ofSeconds(10))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new FsException(mapHttpStatus(response.statusCode()),
                        "CRYPTO returned " + response.statusCode() + ": " + response.body());
            }
            return response.body();
        } catch (FsException e) {
            throw e;
        } catch (Exception e) {
            throw new FsException(ErrorCode.SERVICE_UNAVAILABLE, "CRYPTO call failed: " + path, e);
        }
    }

    private <T> T parseResponse(String json, Class<T> clazz) {
        // 简易 JSON 解析（生产应使用 Jackson/Gson）
        try {
            return com.infr.fs.common.util.JsonUtil.fromJson(json, clazz);
        } catch (Exception e) {
            throw new FsException(ErrorCode.INTERNAL_ERROR, "parse CRYPTO response failed", e);
        }
    }

    private ErrorCode mapHttpStatus(int status) {
        return switch (status) {
            case 404 -> ErrorCode.KEY_NOT_FOUND;
            case 503 -> ErrorCode.HSM_BUSY;
            case 412 -> ErrorCode.INVALID_KEY_STATE;
            default -> ErrorCode.SERVICE_UNAVAILABLE;
        };
    }

    private String toJson(Object obj) {
        return com.infr.fs.common.util.JsonUtil.toJson(obj);
    }
}
