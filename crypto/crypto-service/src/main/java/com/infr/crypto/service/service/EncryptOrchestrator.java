package com.infr.crypto.service.service;

import com.infr.crypto.common.envelope.CiphertextEnvelope;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.hsm.HsmGateway;
import com.infr.crypto.common.hsm.NonceGenerator;
import com.infr.crypto.common.hsm.NonceReuseDetector;
import com.infr.crypto.common.audit.AuditSink;
import com.infr.crypto.common.trace.TraceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 加密编排器（详设 §2.3）
 * <p>
 * 编排步骤：
 * <ol>
 *   <li>参数校验：algorithm/mode 合法、mode != ECB（除非白名单且满足双人审批+强告警）</li>
 *   <li>权限校验：调用方凭据有效（IAM 签发，仅校验）</li>
 *   <li>白名单校验：algorithm-purpose 组合通过 policyClient</li>
 *   <li>经 keyClient.getActiveKeyContext(keyId) 拿当前 Active KeyVersion + DEK 包装密文</li>
 *   <li>信封元数据组装后作为 AAD；DEK 缓存未命中 → hsmGateway.wrap/unwrap + 运算</li>
 *   <li>组装 CiphertextEnvelope 返回；写审计（op=encrypt）</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EncryptOrchestrator {

    private final HsmGateway hsmGateway;
    private final NonceGenerator nonceGenerator;
    private final KeyContextFetcher keyContextFetcher;
    private final PolicyValidator policyValidator;
    private final AuditSink auditSink;

    /**
     * 执行加密
     *
     * @param plaintext 明文
     * @param keyId     密钥 ID
     * @param algorithm 算法（SM4/AES-256）
     * @param mode      模式（GCM/CBC，ECB 默认拒绝）
     * @param aad       附加认证数据
     * @param ctx       审计上下文
     * @return 密文信封
     */
    public CiphertextEnvelope encrypt(byte[] plaintext, String keyId, String algorithm,
                                      String mode, byte[] aad, Map<String, String> ctx) {
        long start = System.currentTimeMillis();
        String traceId = TraceContext.getTraceId();
        String caller = ctx != null ? ctx.getOrDefault("caller", "unknown") : "unknown";

        try {
            // ① 参数校验
            validateParameters(algorithm, mode);

            // ② 权限校验（由 interceptor 完成，此处不重复）

            // ③ 白名单校验
            policyValidator.validateAlgoPurpose(algorithm, mode, null);

            // ④ 获取密钥上下文
            KeyContextFetcher.KeyContext keyCtx = keyContextFetcher.getActiveKeyContext(keyId);

            // ⑤ 生成 Nonce
            byte[] ivNonce = nonceGenerator.generate(keyId);

            // ⑥ 组装信封元数据作为 AAD（D-3）
            CiphertextEnvelope envelope = CiphertextEnvelope.create(
                    keyId, keyCtx.activeVersion(), algorithm, mode, ivNonce, null, null);
            byte[] envelopeAad = envelope.buildAad();
            // 合并外部 AAD 和信封 AAD
            byte[] combinedAad = mergeAad(aad, envelopeAad);

            // ⑦ HSM 加密
            byte[] ciphertextWithTag = hsmGateway.encryptSymmetric(
                    keyCtx.dekHandle(), plaintext, ivNonce, combinedAad);

            // ⑧ 拆分 ciphertext 和 authTag
            int tagLen = 16; // GCM 128-bit tag
            int ctLen = ciphertextWithTag.length - tagLen;
            byte[] ciphertext = new byte[ctLen];
            byte[] authTag = new byte[tagLen];
            System.arraycopy(ciphertextWithTag, 0, ciphertext, 0, ctLen);
            System.arraycopy(ciphertextWithTag, ctLen, authTag, 0, tagLen);

            envelope.setCiphertext(ciphertext);
            envelope.setAuthTag(authTag);

            // ⑨ 审计
            auditSink.write(new AuditSink.AuditEvent(
                    "encrypt", keyId, keyCtx.activeVersion(), caller,
                    algorithm, mode, "success", System.currentTimeMillis() - start, traceId));

            return envelope;

        } catch (CryptoException e) {
            auditSink.write(new AuditSink.AuditEvent(
                    "encrypt", keyId, null, caller,
                    algorithm, mode, "failure:" + e.getErrorCode().code(),
                    System.currentTimeMillis() - start, traceId));
            throw e;
        } catch (Exception e) {
            auditSink.write(new AuditSink.AuditEvent(
                    "encrypt", keyId, null, caller,
                    algorithm, mode, "failure:INTERNAL_ERROR",
                    System.currentTimeMillis() - start, traceId));
            throw new CryptoException(ErrorCode.INTERNAL_ERROR, "encrypt failed", e);
        }
    }

    /**
     * 参数校验（详设 §2.3 ①）
     */
    private void validateParameters(String algorithm, String mode) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "algorithm is required");
        }
        if (mode == null || mode.isBlank()) {
            throw new CryptoException(ErrorCode.INVALID_ARGUMENT, "mode is required");
        }
        // ECB 默认拒绝（除非白名单且满足双人审批+强告警，由 EcbApprovalFlow 处理）
        if ("ECB".equalsIgnoreCase(mode)) {
            throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "ECB mode is rejected by default (AC-15). Use GCM instead.");
        }
        // 校验算法-模式组合
        String algoUpper = algorithm.toUpperCase();
        String modeUpper = mode.toUpperCase();
        if (!isValidAlgoMode(algoUpper, modeUpper)) {
            throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "unsupported algorithm-mode combination: " + algorithm + "/" + mode);
        }
    }

    private boolean isValidAlgoMode(String algorithm, String mode) {
        // 白名单：SM4-GCM, SM4-CBC, AES-256-GCM, AES-256-CBC
        return switch (algorithm + "-" + mode) {
            case "SM4-GCM", "SM4-CBC", "AES-256-GCM", "AES-256-CBC", "AES-GCM" -> true;
            default -> false;
        };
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
