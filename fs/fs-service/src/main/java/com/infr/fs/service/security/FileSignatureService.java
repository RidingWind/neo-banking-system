package com.infr.fs.service.security;

import com.infr.fs.common.crypto.CryptoClient;
import com.infr.fs.common.crypto.CryptoContracts;
import com.infr.fs.common.hashchain.Sm3Util;
import com.infr.fs.service.config.FsProperties;
import org.springframework.stereotype.Service;

/**
 * 文件签名服务（FS 详设 §4.6 防重放签名）
 * <p>
 * 对文件内容（或其摘要）做 SM2 签名，用于传输防重放与完整性校验。
 * 依赖 CRYPTO 平台的文件签名密钥（key_id=sign）。
 */
@Service
public class FileSignatureService {

    private final CryptoClient cryptoClient;
    private final FsProperties props;

    public FileSignatureService(CryptoClient cryptoClient, FsProperties props) {
        this.cryptoClient = cryptoClient;
        this.props = props;
    }

    /**
     * 对文件内容签名。
     *
     * @param content 文件明文内容
     * @return Base64 签名值
     */
    public String signFile(byte[] content) {
        byte[] digest = Sm3Util.hash(content);
        CryptoContracts.Sm2SignResponse resp = cryptoClient.fileSign(digest, props.getCrypto().getFileSignKeyId());
        return resp.getSignature();
    }

    /**
     * 对消息签名（防重放：timestamp + nonce + body 摘要）。
     */
    public String signRequest(long timestamp, String nonce, String bodyHash) {
        byte[] msg = Sm3Util.hash(
                String.valueOf(timestamp).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                nonce.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                bodyHash.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        CryptoContracts.Sm2SignResponse resp = cryptoClient.fileSign(msg, props.getCrypto().getFileSignKeyId());
        return resp.getSignature();
    }
}
