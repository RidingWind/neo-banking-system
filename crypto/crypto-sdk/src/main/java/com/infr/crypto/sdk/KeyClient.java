package com.infr.crypto.sdk;

import io.grpc.Channel;

/**
 * 密钥管理客户端（gRPC stub 封装）
 * <p>
 * SDK 用户通过此客户端调用 key-service 的 gRPC 接口。
 */
public class KeyClient {

    private final com.infr.crypto.api.proto.KeyServiceGrpc.KeyServiceBlockingStub stub;

    public KeyClient(Channel channel) {
        this.stub = com.infr.crypto.api.proto.KeyServiceGrpc.newBlockingStub(channel);
    }

    /**
     * 创建密钥
     */
    public String createKey(String domain, String algorithm, String purpose,
                            int validDays, String keyType, String kekId, String operator) {
        com.infr.crypto.api.proto.CreateKeyRequest request = com.infr.crypto.api.proto.CreateKeyRequest.newBuilder()
                .setDomain(domain)
                .setAlgorithm(algorithm)
                .setPurpose(purpose)
                .setValidDays(validDays)
                .setKeyType(keyType)
                .setKekId(kekId != null ? kekId : "")
                .setOperator(operator)
                .build();

        com.infr.crypto.api.proto.KeyDetail resp = stub.createKey(request);
        return resp.getKeyId();
    }

    /**
     * 轮换密钥（双人复核）
     */
    public com.infr.crypto.api.proto.KeyDetail rotateKey(String keyId, String operator, String approver) {
        com.infr.crypto.api.proto.RotateKeyRequest request = com.infr.crypto.api.proto.RotateKeyRequest.newBuilder()
                .setKeyId(keyId)
                .setOperator(operator)
                .setApprover(approver)
                .build();
        return stub.rotateKey(request);
    }

    /**
     * 销毁密钥（双人复核 + 依赖检测）
     */
    public com.infr.crypto.api.proto.DestroyResponse destroyKey(String keyId, int keyVersion,
                                                                  String operator, String approver, String reason) {
        com.infr.crypto.api.proto.DestroyKeyRequest request = com.infr.crypto.api.proto.DestroyKeyRequest.newBuilder()
                .setKeyId(keyId)
                .setKeyVersion(keyVersion)
                .setOperator(operator)
                .setApprover(approver)
                .setReason(reason)
                .build();
        return stub.destroyKey(request);
    }

    /**
     * 获取密钥详情
     */
    public com.infr.crypto.api.proto.KeyDetail getKeyDetail(String keyId) {
        return stub.getKeyDetail(
                com.infr.crypto.api.proto.GetKeyDetailRequest.newBuilder().setKeyId(keyId).build());
    }
}
