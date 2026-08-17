package com.infr.crypto.common.hsm;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Nonce 生成器（详设 §2.4, D-2）
 * <p>
 * iv_nonce 采用 96-bit "随机 + 全局计数器"组合：
 * <ul>
 *   <li>前 64-bit：全局单调递增计数器（进程内维护，多实例由 HSM 侧保证全局唯一）</li>
 *   <li>后 32-bit：SecureRandom 随机数</li>
 * </ul>
 * 计数器由 HSM 侧维护单调递增（承接 D-2）；HSM 适配层附带防重用检测（NRE 检测）。
 */
public class NonceGenerator {

    /** GCM 推荐 Nonce 长度：96-bit = 12 字节 */
    public static final int NONCE_LENGTH = 12;

    private static final AtomicLong GLOBAL_COUNTER = new AtomicLong(0);

    private final SecureRandom secureRandom;
    private final NonceReuseDetector reuseDetector;

    public NonceGenerator(SecureRandom secureRandom, NonceReuseDetector reuseDetector) {
        this.secureRandom = secureRandom;
        this.reuseDetector = reuseDetector;
    }

    public NonceGenerator() {
        this(new SecureRandom(), new NonceReuseDetector());
    }

    /**
     * 生成 96-bit Nonce（随机 + 全局计数器组合）
     *
     * @param keyId 密钥 ID（用于 Nonce 重用检测的作用域）
     * @return 12 字节 Nonce
     */
    public byte[] generate(String keyId) {
        // 前 8 字节：全局计数器（大端）
        long counter = GLOBAL_COUNTER.incrementAndGet();
        // 后 4 字节：随机数
        byte[] randomPart = new byte[4];
        secureRandom.nextBytes(randomPart);

        byte[] nonce = new byte[NONCE_LENGTH];
        // 大端写入计数器
        for (int i = 7; i >= 0; i--) {
            nonce[i] = (byte) (counter >>> (8 * (7 - i)));
        }
        System.arraycopy(randomPart, 0, nonce, 8, 4);

        // 防重用检测（NRE）
        if (reuseDetector != null && !reuseDetector.checkAndRegister(keyId, nonce)) {
            // 理论上极低概率，但若发生则抛出 NONCE_REUSE
            throw new CryptoException(ErrorCode.NONCE_REUSE,
                    "nonce collision detected for keyId=" + keyId);
        }

        return nonce;
    }

    /**
     * 获取当前计数器值（用于诊断/监控）
     */
    public long currentCounter() {
        return GLOBAL_COUNTER.get();
    }
}
