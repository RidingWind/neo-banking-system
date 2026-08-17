package com.infr.crypto.sdk;

import com.infr.crypto.common.envelope.CiphertextEnvelope;
import com.infr.crypto.common.envelope.EnvelopeCodec;
import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.crypto.common.trace.TraceContext;
import io.grpc.Channel;

import java.util.Map;

/**
 * 加密客户端（gRPC stub 封装）
 * <p>
 * SDK 用户通过此客户端调用 crypto-service 的 gRPC 接口。
 * 封装信封编解码、错误处理、追踪上下文注入。
 */
public class CryptoClient {

    private final com.infr.crypto.api.proto.CryptoServiceGrpc.CryptoServiceBlockingStub stub;

    public CryptoClient(Channel channel) {
        this.stub = com.infr.crypto.api.proto.CryptoServiceGrpc.newBlockingStub(channel);
    }

    /**
     * 加密（返回 Base64 编码的密文信封）
     */
    public String encrypt(byte[] plaintext, String keyId, String algorithm, String mode,
                          byte[] aad, Map<String, String> ctx) {
        String traceId = TraceContext.generateTraceId();
        com.infr.crypto.api.proto.EncryptRequest request = com.infr.crypto.api.proto.EncryptRequest.newBuilder()
                .setPlaintext(com.google.protobuf.ByteString.copyFrom(plaintext))
                .setKeyId(keyId)
                .setAlgorithm(algorithm)
                .setMode(mode)
                .setAad(aad != null ? com.google.protobuf.ByteString.copyFrom(aad) : com.google.protobuf.ByteString.EMPTY)
                .putAllCtx(ctx != null ? ctx : Map.of())
                .build();

        try {
            com.infr.crypto.api.proto.EncryptResponse resp = stub.withDeadlineAfter(
                    30, java.util.concurrent.TimeUnit.SECONDS).encrypt(request);
            return EnvelopeCodec.encodeToBase64(convertProtoEnvelope(resp.getEnvelope()));
        } catch (io.grpc.StatusRuntimeException e) {
            throw mapGrpcError(e);
        }
    }

    /**
     * 解密（传入 Base64 编码的密文信封，返回明文）
     */
    public byte[] decrypt(String envelopeBase64, byte[] aad) {
        CiphertextEnvelope envelope = EnvelopeCodec.decodeFromBase64(envelopeBase64);

        com.infr.crypto.api.proto.DecryptRequest request = com.infr.crypto.api.proto.DecryptRequest.newBuilder()
                .setEnvelope(buildProtoEnvelope(envelope))
                .setAad(aad != null ? com.google.protobuf.ByteString.copyFrom(aad) : com.google.protobuf.ByteString.EMPTY)
                .build();

        try {
            com.infr.crypto.api.proto.DecryptResponse resp = stub.withDeadlineAfter(
                    30, java.util.concurrent.TimeUnit.SECONDS).decrypt(request);
            return resp.getPlaintext().toByteArray();
        } catch (io.grpc.StatusRuntimeException e) {
            throw mapGrpcError(e);
        }
    }

    /**
     * 签名
     */
    public byte[] sign(byte[] data, String keyId, String algorithm) {
        com.infr.crypto.api.proto.SignRequest request = com.infr.crypto.api.proto.SignRequest.newBuilder()
                .setData(com.google.protobuf.ByteString.copyFrom(data))
                .setKeyId(keyId)
                .setAlgorithm(algorithm != null ? algorithm : "SM2")
                .build();

        try {
            com.infr.crypto.api.proto.SignResponse resp = stub.sign(request);
            return resp.getSignature().toByteArray();
        } catch (io.grpc.StatusRuntimeException e) {
            throw mapGrpcError(e);
        }
    }

    /**
     * 验签
     */
    public boolean verify(byte[] data, byte[] signature, String keyId, String algorithm) {
        com.infr.crypto.api.proto.VerifyRequest request = com.infr.crypto.api.proto.VerifyRequest.newBuilder()
                .setData(com.google.protobuf.ByteString.copyFrom(data))
                .setSignature(com.google.protobuf.ByteString.copyFrom(signature))
                .setKeyId(keyId)
                .setAlgorithm(algorithm != null ? algorithm : "SM2")
                .build();

        try {
            com.infr.crypto.api.proto.VerifyResponse resp = stub.verify(request);
            return resp.getValid();
        } catch (io.grpc.StatusRuntimeException e) {
            throw mapGrpcError(e);
        }
    }

    /**
     * 哈希
     */
    public byte[] hash(byte[] data, String algorithm) {
        com.infr.crypto.api.proto.HashRequest request = com.infr.crypto.api.proto.HashRequest.newBuilder()
                .setData(com.google.protobuf.ByteString.copyFrom(data))
                .setAlgorithm(algorithm != null ? algorithm : "SM3")
                .build();

        try {
            com.infr.crypto.api.proto.HashResponse resp = stub.hash(request);
            return resp.getDigest().toByteArray();
        } catch (io.grpc.StatusRuntimeException e) {
            throw mapGrpcError(e);
        }
    }

    private com.infr.crypto.api.proto.CiphertextEnvelope buildProtoEnvelope(CiphertextEnvelope env) {
        return com.infr.crypto.api.proto.CiphertextEnvelope.newBuilder()
                .setMagic(com.google.protobuf.ByteString.copyFrom(env.getMagic()))
                .setKeyId(env.getKeyId())
                .setKeyVersion(env.getKeyVersion())
                .setAlgorithm(env.getAlgorithm())
                .setMode(env.getMode())
                .setIvNonce(com.google.protobuf.ByteString.copyFrom(env.getIvNonce()))
                .setCiphertext(com.google.protobuf.ByteString.copyFrom(env.getCiphertext()))
                .setAuthTag(env.getAuthTag() != null
                        ? com.google.protobuf.ByteString.copyFrom(env.getAuthTag())
                        : com.google.protobuf.ByteString.EMPTY)
                .setEnvelopeFormatVersion(env.getEnvelopeFormatVersion())
                .build();
    }

    private CiphertextEnvelope convertProtoEnvelope(com.infr.crypto.api.proto.CiphertextEnvelope proto) {
        return CiphertextEnvelope.builder()
                .magic(proto.getMagic().toByteArray())
                .keyId(proto.getKeyId())
                .keyVersion(proto.getKeyVersion())
                .algorithm(proto.getAlgorithm())
                .mode(proto.getMode())
                .ivNonce(proto.getIvNonce().toByteArray())
                .ciphertext(proto.getCiphertext().toByteArray())
                .authTag(proto.getAuthTag().isEmpty() ? null : proto.getAuthTag().toByteArray())
                .envelopeFormatVersion(proto.getEnvelopeFormatVersion())
                .build();
    }

    private CryptoException mapGrpcError(io.grpc.StatusRuntimeException e) {
        ErrorCode code = switch (e.getStatus().getCode()) {
            case NOT_FOUND -> ErrorCode.KEY_NOT_FOUND;
            case FAILED_PRECONDITION -> ErrorCode.KEY_DESTROYED;
            case INVALID_ARGUMENT -> ErrorCode.INVALID_ARGUMENT;
            case PERMISSION_DENIED -> ErrorCode.PERMISSION_DENIED;
            case UNAUTHENTICATED -> ErrorCode.AUTH_FAILED;
            case ALREADY_EXISTS -> ErrorCode.DUPLICATE_IDEMPOTENCY;
            case UNAVAILABLE -> ErrorCode.HSM_BUSY;
            default -> ErrorCode.INTERNAL_ERROR;
        };
        return new CryptoException(code, e.getStatus().getDescription(), e);
    }
}
