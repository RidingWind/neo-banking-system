package com.infr.crypto.service.service;

import com.infr.crypto.common.hsm.HsmGateway;
import com.infr.crypto.common.audit.Sm3Util;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.MessageDigest;

/**
 * 哈希与 HMAC 服务（详设 §2.2 HashRequest/HmacRequest）
 */
@Service
@RequiredArgsConstructor
public class HashHmacService {

    private final HsmGateway hsmGateway;
    private final KeyContextFetcher keyContextFetcher;

    /**
     * 哈希计算
     *
     * @param data      原始数据
     * @param algorithm 算法（SM3 / SHA-256）
     * @return 摘要
     */
    public byte[] hash(byte[] data, String algorithm) {
        if (data == null || data.length == 0) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "data is empty");
        }
        String algo = algorithm != null ? algorithm.toUpperCase() : "SM3";
        return switch (algo) {
            case "SM3" -> Sm3Util.hash(data);
            case "SHA-256", "SHA256" -> {
                try {
                    yield MessageDigest.getInstance("SHA-256").digest(data);
                } catch (Exception e) {
                    throw new CryptoException(ErrorCode.INTERNAL_ERROR, "SHA-256 not available", e);
                }
            }
            default -> throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "unsupported hash algorithm: " + algorithm);
        };
    }

    /**
     * HMAC 计算
     *
     * @param data      原始数据
     * @param keyId     HMAC 密钥 ID
     * @param algorithm 算法（HMAC-SM3 / HMAC-SHA256）
     * @return MAC 值
     */
    public byte[] hmac(byte[] data, String keyId, String algorithm) {
        if (data == null || data.length == 0) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "data is empty");
        }
        KeyContextFetcher.KeyContext keyCtx = keyContextFetcher.getActiveKeyContext(keyId);

        String algo = algorithm != null ? algorithm.toUpperCase() : "HMAC-SM3";
        String hmacAlgo = switch (algo) {
            case "HMAC-SM3" -> "HmacSM3";
            case "HMAC-SHA256", "HMAC-SHA-256" -> "HmacSHA256";
            default -> throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "unsupported HMAC algorithm: " + algorithm);
        };

        try {
            // 注意：实际密钥应从 HSM 获取，这里用 keyContext 中的包装密钥简化处理
            // 生产应由 HSM 提供 HMAC 运算接口
            Mac mac = Mac.getInstance(hmacAlgo, "BC");
            // 此处简化：实际应通过 HSM 获取 HMAC 密钥
            byte[] keyBytes = keyCtx.wrappedDek() != null ? keyCtx.wrappedDek() : new byte[32];
            mac.init(new SecretKeySpec(keyBytes, hmacAlgo));
            return mac.doFinal(data);
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.INTERNAL_ERROR, "HMAC computation failed", e);
        }
    }
}
