package com.infr.crypto.common.error;

import lombok.Getter;

/**
 * 平台统一业务异常
 * <p>
 * 所有模块抛出此异常，由全局异常处理器转换为统一响应。
 */
@Getter
public class CryptoException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String detail;

    public CryptoException(ErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.detail = null;
    }

    public CryptoException(ErrorCode errorCode, String detail) {
        super(errorCode.message() + ": " + detail);
        this.errorCode = errorCode;
        this.detail = detail;
    }

    public CryptoException(ErrorCode errorCode, String detail, Throwable cause) {
        super(errorCode.message() + ": " + detail, cause);
        this.errorCode = errorCode;
        this.detail = detail;
    }

    public CryptoException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.message(), cause);
        this.errorCode = errorCode;
        this.detail = null;
    }
}
