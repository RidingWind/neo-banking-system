package com.infr.fs.common.error;

import lombok.Getter;

/**
 * FS 统一业务异常
 */
@Getter
public class FsException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String detail;

    public FsException(ErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.detail = null;
    }

    public FsException(ErrorCode errorCode, String detail) {
        super(errorCode.message() + ": " + detail);
        this.errorCode = errorCode;
        this.detail = detail;
    }

    public FsException(ErrorCode errorCode, String detail, Throwable cause) {
        super(errorCode.message() + ": " + detail, cause);
        this.errorCode = errorCode;
        this.detail = detail;
    }
}
