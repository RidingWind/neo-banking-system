package com.infr.crypto.ops.common;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器（详设 §9.2 统一错误处理）。
 * <p>
 * 将 {@link CryptoException} 转换为统一响应结构，
 * 其他异常统一映射为 INTERNAL_ERROR。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务异常。
     *
     * @param ex 业务异常
     * @return 统一错误响应
     */
    @ExceptionHandler(CryptoException.class)
    public ResponseEntity<ApiResult<Void>> handleCryptoException(CryptoException ex) {
        log.warn("业务异常: code={}, detail={}", ex.getErrorCode().code(), ex.getDetail());
        ApiResult<Void> body = ApiResult.error(ex.getErrorCode(), ex.getDetail());
        return ResponseEntity.status(ex.getErrorCode().httpStatus()).body(body);
    }

    /**
     * 处理非法参数异常。
     *
     * @param ex 参数异常
     * @return 统一错误响应
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResult<Void>> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("参数异常: {}", ex.getMessage());
        ApiResult<Void> body = ApiResult.error(ErrorCode.INVALID_ARGUMENT, ex.getMessage());
        return ResponseEntity.status(ErrorCode.INVALID_ARGUMENT.httpStatus()).body(body);
    }

    /**
     * 兜底异常处理。
     *
     * @param ex 未知异常
     * @return 统一错误响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResult<Void>> handleException(Exception ex) {
        log.error("内部错误", ex);
        ApiResult<Void> body = ApiResult.error(ErrorCode.INTERNAL_ERROR);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.httpStatus()).body(body);
    }
}
