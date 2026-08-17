package com.infr.crypto.service.service;

import com.infr.crypto.common.envelope.CiphertextEnvelope;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.hsm.HsmGateway;
import com.infr.crypto.common.audit.AuditSink;
import com.infr.crypto.common.trace.TraceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 解密编排器（详设 §2.3, §2.4）
 * <p>
 * 解密路径由 key-service 返回密钥状态；若为 Destroyed/Revoked 直接拒绝（返回 KEY_DESTROYED）。
 * 信封元数据纳入 GCM AAD 认证保护，篡改版本号会被 GCM authTag 校验拦截。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DecryptOrchestrator {

    private final HsmGateway hsmGateway;
    private final KeyContextFetcher keyContextFetcher;
    private final AuditSink auditSink;

    /**
     * 执行解密
     *
     * @param envelope 密文信封
     * @param aad      附加认证数据
     * @return 明文
     */
    public byte[] decrypt(CiphertextEnvelope envelope, byte[] aad) {
        long start = System.currentTimeMillis();
        String traceId = TraceContext.getTraceId();
        String keyId = envelope.getKeyId();

        try {
            // ① 获取密钥上下文（含状态校验）
            KeyContextFetcher.KeyContext keyCtx = keyContextFetcher.getKeyContext(
                    keyId, envelope.getKeyVersion());

            // ② 解密前状态校验（§2.4）
            if ("Destroyed".equalsIgnoreCase(keyCtx.keyStatus())) {
                throw new CryptoException(ErrorCode.KEY_DESTROYED,
                        "key " + keyId + " v" + envelope.getKeyVersion() + " is destroyed");
            }
            if ("Revoked".equalsIgnoreCase(keyCtx.keyStatus())) {
                throw new CryptoException(ErrorCode.KEY_DESTROYED,
                        "key " + keyId + " v" + envelope.getKeyVersion() + " is revoked");
            }

            // ③ 重组 AAD（信封元数据 + 外部 AAD）
            byte[] envelopeAad = envelope.buildAad();
            byte[] combinedAad = mergeAad(aad, envelopeAad);

            // ④ HSM 解密（GCM authTag 校验 AAD 完整性）
            byte[] ciphertextWithTag = envelope.getCiphertextWithTag();
            byte[] plaintext = hsmGateway.decryptSymmetric(
                    keyCtx.dekHandle(), ciphertextWithTag, envelope.getIvNonce(), combinedAad);

            // ⑤ 审计
            auditSink.write(new AuditSink.AuditEvent(
                    "decrypt", keyId, envelope.getKeyVersion(), "unknown",
                    envelope.getAlgorithm(), envelope.getMode(), "success",
                    System.currentTimeMillis() - start, traceId));

            return plaintext;

        } catch (CryptoException e) {
            auditSink.write(new AuditSink.AuditEvent(
                    "decrypt", keyId, envelope.getKeyVersion(), "unknown",
                    envelope.getAlgorithm(), envelope.getMode(),
                    "failure:" + e.getErrorCode().code(),
                    System.currentTimeMillis() - start, traceId));
            throw e;
        } catch (Exception e) {
            auditSink.write(new AuditSink.AuditEvent(
                    "decrypt", keyId, envelope.getKeyVersion(), "unknown",
                    envelope.getAlgorithm(), envelope.getMode(), "failure:INTERNAL_ERROR",
                    System.currentTimeMillis() - start, traceId));
            throw new CryptoException(ErrorCode.INTERNAL_ERROR, "decrypt failed", e);
        }
    }

    private byte[] mergeAad(byte[] externalAad, byte[] envelopeAad) {
        if (externalAad == null || externalAad.length == 0) {
            return envelopeAad;
        }
        byte[] result = new byte[externalAad.length + envelopeAad.length];
        System.arraycopy(externalAad, 0, result, 0, externalAad.length);
        System.arraycopy(envelopeAad, 0, result, externalAad.length, envelopeAad.length);
        return result;
    }
}
