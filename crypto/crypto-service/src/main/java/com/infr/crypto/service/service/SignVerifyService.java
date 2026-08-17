package com.infr.crypto.service.service;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.hsm.HsmGateway;
import com.infr.crypto.common.audit.Sm3Util;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 签名验签服务（详设 §2.2 SignRequest/VerifyRequest）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignVerifyService {

    private final HsmGateway hsmGateway;
    private final KeyContextFetcher keyContextFetcher;
    private final PolicyValidator policyValidator;

    /**
     * 签名
     *
     * @param data      待签名数据
     * @param keyId     签名密钥 ID
     * @param algorithm 签名算法（SM2/RSA-PSS）
     * @return 签名值
     */
    public byte[] sign(byte[] data, String keyId, String algorithm) {
        // 校验密钥用途为 signing
        KeyContextFetcher.KeyContext keyCtx = keyContextFetcher.getActiveKeyContext(keyId);
        policyValidator.validateOneKeyOnePurpose(keyId, "signing", keyCtx.purpose());

        // SM2 签名：通常对 SM3 摘要签名
        byte[] toSign = data;
        if ("SM2".equalsIgnoreCase(algorithm) || algorithm == null) {
            toSign = Sm3Util.hash(data);
        }

        return hsmGateway.sign(keyCtx.dekHandle(), toSign);
    }

    /**
     * 验签
     *
     * @param data      原始数据
     * @param signature 签名值
     * @param keyId     验签密钥 ID
     * @param algorithm 签名算法
     * @return 是否验签通过
     */
    public boolean verify(byte[] data, byte[] signature, String keyId, String algorithm) {
        try {
            KeyContextFetcher.KeyContext keyCtx = keyContextFetcher.getActiveKeyContext(keyId);

            byte[] toVerify = data;
            if ("SM2".equalsIgnoreCase(algorithm) || algorithm == null) {
                toVerify = Sm3Util.hash(data);
            }

            return hsmGateway.verify(keyCtx.dekHandle(), toVerify, signature);
        } catch (CryptoException e) {
            log.warn("verify failed: keyId={}, errorCode={}", keyId, e.getErrorCode().code());
            return false;
        }
    }
}
