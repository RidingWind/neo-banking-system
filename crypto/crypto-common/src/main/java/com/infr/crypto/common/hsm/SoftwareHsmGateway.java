package com.infr.crypto.common.hsm;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import org.bouncycastle.crypto.digests.SM3Digest;
import org.bouncycastle.crypto.engines.AESEngine;
import org.bouncycastle.crypto.engines.SM4Engine;
import org.bouncycastle.crypto.modes.GCMBlockCipher;
import org.bouncycastle.crypto.params.AEADParameters;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.bouncycastle.crypto.params.KeyParameter;
import org.bouncycastle.crypto.signers.SM2Signer;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

import javax.crypto.KeyGenerator;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Security;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * HSM 软件兜底实现（详设 D-2）
 * <p>
 * 基于 BouncyCastle 实现 SM2/SM3/SM4/AES-256-GCM 等国密与国际算法。
 * <b>仅供开发/测试使用</b>，生产环境必须替换为国密认证 HSM 厂商实现（FIPS 140-2 L3 + 认证 DRBG）。
 * <p>
 * 安全说明：
 * <ul>
 *   <li>密钥在内存中以 byte[] 存储（生产应使用 HSM 硬件保护）</li>
 *   <li>DRBG 使用 SHA-256 DRBG（生产应由 HSM 认证 DRBG 提供）</li>
 *   <li>销毁时将内存清零</li>
 * </ul>
 */
public class SoftwareHsmGateway implements HsmGateway, AutoCloseable {

    static {
        Security.addProvider(new BouncyCastleProvider());
    }

    /** GCM authTag 长度（字节） */
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_TAG_LENGTH_BYTES = GCM_TAG_LENGTH_BITS / 8;

    /** 密钥句柄 → 密钥材料 */
    private final Map<String, KeyMaterial> keyStore = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();
    private final NonceGenerator nonceGenerator = new NonceGenerator(secureRandom, null);

    @Override
    public String generateKey(String algorithm, String keyType) {
        String handle = generateHandle(algorithm, keyType);
        try {
            switch (algorithm.toUpperCase()) {
                case "SM4" -> {
                    byte[] key = new byte[16]; // SM4: 128-bit
                    secureRandom.nextBytes(key);
                    keyStore.put(handle, new KeyMaterial(algorithm, keyType, key, null));
                }
                case "AES-256" -> {
                    KeyGenerator kg = KeyGenerator.getInstance("AES");
                    kg.init(256, secureRandom);
                    byte[] key = kg.generateKey().getEncoded();
                    keyStore.put(handle, new KeyMaterial(algorithm, keyType, key, null));
                }
                case "SM2" -> {
                    KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC", "BC");
                    ECGenParameterSpec spec = new ECGenParameterSpec("sm2p256v1");
                    kpg.initialize(spec, secureRandom);
                    KeyPair kp = kpg.generateKeyPair();
                    keyStore.put(handle, new KeyMaterial(algorithm, keyType,
                            kp.getPrivate().getEncoded(), kp.getPublic().getEncoded()));
                }
                default -> throw new CryptoException(ErrorCode.ALGO_DISABLED,
                        "unsupported algorithm: " + algorithm);
            }
            return handle;
        } catch (CryptoException e) {
            throw e;
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.INTERNAL_ERROR, "generateKey failed: " + algorithm, e);
        }
    }

    @Override
    public byte[] wrapKey(String dekHandle, String kekHandle) {
        KeyMaterial dek = getKeyMaterial(dekHandle);
        KeyMaterial kek = getKeyMaterial(kekHandle);
        // 用 KEK 对称加密 DEK（KEK 和 DEK 都是对称密钥时）
        byte[] ivNonce = nonceGenerator.generate(kekHandle);
        byte[] wrapped = encryptSymmetric(kekHandle, dek.keyMaterial(), ivNonce, null);
        // 返回 ivNonce || wrapped（便于解包时恢复）
        byte[] result = new byte[NonceGenerator.NONCE_LENGTH + wrapped.length];
        System.arraycopy(ivNonce, 0, result, 0, NonceGenerator.NONCE_LENGTH);
        System.arraycopy(wrapped, 0, result, NonceGenerator.NONCE_LENGTH, wrapped.length);
        return result;
    }

    @Override
    public String unwrapKey(byte[] wrappedDek, String kekHandle) {
        // 拆分 ivNonce 和密文
        byte[] ivNonce = new byte[NonceGenerator.NONCE_LENGTH];
        byte[] ciphertext = new byte[wrappedDek.length - NonceGenerator.NONCE_LENGTH];
        System.arraycopy(wrappedDek, 0, ivNonce, 0, NonceGenerator.NONCE_LENGTH);
        System.arraycopy(wrappedDek, NonceGenerator.NONCE_LENGTH, ciphertext, 0, ciphertext.length);

        byte[] dekBytes = decryptSymmetric(kekHandle, ciphertext, ivNonce, null);
        // 生成新句柄
        KeyMaterial kek = getKeyMaterial(kekHandle);
        String handle = generateHandle(kek.algorithm(), "DEK");
        keyStore.put(handle, new KeyMaterial(kek.algorithm(), "DEK", dekBytes, null));
        return handle;
    }

    @Override
    public byte[] encryptSymmetric(String keyHandle, byte[] plaintext, byte[] ivNonce, byte[] aad) {
        KeyMaterial km = getKeyMaterial(keyHandle);
        try {
            GCMBlockCipher cipher = createGcmCipher(km.algorithm());
            KeyParameter key = new KeyParameter(km.keyMaterial());
            AEADParameters params = new AEADParameters(key, GCM_TAG_LENGTH_BITS, ivNonce, aad);
            cipher.init(true, params);

            byte[] output = new byte[cipher.getOutputSize(plaintext.length)];
            int len = cipher.processBytes(plaintext, 0, plaintext.length, output, 0);
            len += cipher.doFinal(output, len);

            // 分离 ciphertext 和 authTag
            int ctLen = len - GCM_TAG_LENGTH_BYTES;
            byte[] result = new byte[len];
            System.arraycopy(output, 0, result, 0, len);
            return result; // ciphertext || authTag
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.INTERNAL_ERROR, "encryptSymmetric failed", e);
        }
    }

    @Override
    public byte[] decryptSymmetric(String keyHandle, byte[] ciphertextWithTag, byte[] ivNonce, byte[] aad) {
        KeyMaterial km = getKeyMaterial(keyHandle);
        try {
            GCMBlockCipher cipher = createGcmCipher(km.algorithm());
            KeyParameter key = new KeyParameter(km.keyMaterial());
            AEADParameters params = new AEADParameters(key, GCM_TAG_LENGTH_BITS, ivNonce, aad);
            cipher.init(false, params);

            byte[] output = new byte[cipher.getOutputSize(ciphertextWithTag.length)];
            int len = cipher.processBytes(ciphertextWithTag, 0, ciphertextWithTag.length, output, 0);
            len += cipher.doFinal(output, len);

            byte[] result = new byte[len];
            System.arraycopy(output, 0, result, 0, len);
            return result;
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.DECRYPT_FAILED, "decryptSymmetric failed (AAD mismatch or corrupt)", e);
        }
    }

    @Override
    public byte[] sign(String keyHandle, byte[] data) {
        KeyMaterial km = getKeyMaterial(keyHandle);
        if (!"SM2".equalsIgnoreCase(km.algorithm())) {
            throw new CryptoException(ErrorCode.ALGO_DISABLED, "sign only supports SM2, got: " + km.algorithm());
        }
        try {
            // 使用 BouncyCastle 底层 SM2Signer + SM3 摘要实现国密签名
            SM2Signer signer = new SM2Signer(new SM3Digest());
            ECPrivateKeyParameters privParams = extractSm2PrivateParams(km);
            signer.init(true, privParams);
            signer.update(data, 0, data.length);
            return signer.generateSignature();
        } catch (CryptoException e) {
            throw e;
        } catch (Exception e) {
            throw new CryptoException(ErrorCode.INTERNAL_ERROR, "sign failed", e);
        }
    }

    @Override
    public boolean verify(String keyHandle, byte[] data, byte[] signatureBytes) {
        KeyMaterial km = getKeyMaterial(keyHandle);
        if (!"SM2".equalsIgnoreCase(km.algorithm())) {
            throw new CryptoException(ErrorCode.ALGO_DISABLED, "verify only supports SM2, got: " + km.algorithm());
        }
        try {
            SM2Signer verifier = new SM2Signer(new SM3Digest());
            ECPublicKeyParameters pubParams = extractSm2PublicParams(km);
            verifier.init(false, pubParams);
            verifier.update(data, 0, data.length);
            return verifier.verifySignature(signatureBytes);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void destroyKey(String keyHandle) {
        KeyMaterial km = keyStore.remove(keyHandle);
        if (km != null) {
            km.zeroOut(); // 内存清零
        }
    }

    @Override
    public boolean healthCheck() {
        return true; // 软件实现始终健康
    }

    @Override
    public void close() {
        // 销毁所有密钥（内存清零）
        keyStore.values().forEach(KeyMaterial::zeroOut);
        keyStore.clear();
    }

    // === 辅助方法 ===

    private KeyMaterial getKeyMaterial(String handle) {
        KeyMaterial km = keyStore.get(handle);
        if (km == null) {
            throw new CryptoException(ErrorCode.KEY_NOT_FOUND, "key handle not found: " + handle);
        }
        return km;
    }

    private GCMBlockCipher createGcmCipher(String algorithm) {
        return switch (algorithm.toUpperCase()) {
            case "SM4" -> new org.bouncycastle.crypto.modes.GCMBlockCipher(new SM4Engine());
            case "AES-256", "AES" -> new org.bouncycastle.crypto.modes.GCMBlockCipher(new AESEngine());
            default -> throw new CryptoException(ErrorCode.ALGO_DISABLED,
                    "GCM not supported for algorithm: " + algorithm);
        };
    }

    private String generateHandle(String algorithm, String keyType) {
        byte[] random = new byte[16];
        secureRandom.nextBytes(random);
        return algorithm + "-" + keyType + "-" + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private ECPrivateKeyParameters extractSm2PrivateParams(KeyMaterial km) throws Exception {
        // 私钥以 PKCS#8 编码存储（kp.getPrivate().getEncoded()）
        java.security.KeyFactory kf = java.security.KeyFactory.getInstance("EC", "BC");
        java.security.PrivateKey privKey =
                kf.generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(km.keyMaterial()));
        return (ECPrivateKeyParameters) org.bouncycastle.jcajce.provider.asymmetric.util.ECUtil
                .generatePrivateKeyParameter(privKey);
    }

    private ECPublicKeyParameters extractSm2PublicParams(KeyMaterial km) throws Exception {
        // 公钥以 X.509 编码存储（kp.getPublic().getEncoded()）
        java.security.KeyFactory kf = java.security.KeyFactory.getInstance("EC", "BC");
        java.security.PublicKey pubKey =
                kf.generatePublic(new java.security.spec.X509EncodedKeySpec(km.publicKey()));
        return (ECPublicKeyParameters) org.bouncycastle.jcajce.provider.asymmetric.util.ECUtil
                .generatePublicKeyParameter(pubKey);
    }

    /**
     * 密钥材料（含算法、类型、密钥字节、公钥编码）
     */
    private record KeyMaterial(String algorithm, String keyType, byte[] keyMaterial, byte[] publicKey) {
        void zeroOut() {
            if (keyMaterial != null) {
                java.util.Arrays.fill(keyMaterial, (byte) 0);
            }
        }
    }
}
