package com.infr.fs.service.gateway;

import com.infr.fs.api.dto.ApiResp;
import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理（FS 详设 §二）
 * <p>
 * 幂等命中（DUPLICATE）返回 HTTP 409，body 携带终态解包信息。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(FsException.class)
    public ResponseEntity<ApiResp<Void>> handleFsException(FsException e) {
        ErrorCode code = e.getErrorCode();
        ApiResp<Void> resp = ApiResp.error(code.code(), e.getMessage());
        return ResponseEntity.status(code.httpStatus()).body(resp);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResp<Void>> handleValidation(MethodArgumentNotValidException e) {
        ApiResp<Void> resp = ApiResp.error(ErrorCode.INVALID_ARGUMENT.code(), e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(resp);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResp<Void>> handleGeneric(Exception e) {
        log.error("未捕获异常", e);
        ApiResp<Void> resp = ApiResp.error(ErrorCode.INTERNAL_ERROR.code(), "系统内部错误");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(resp);
    }
}
