package com.infr.fs.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应封装（FS 详设 §二）
 * <p>
 * 所有响应统一封装：{ "code": "OK|DUPLICATE|...", "message": "...", "data": {...}, "traceId": "..." }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiResp<T> {

    private String code;
    private String message;
    private T data;
    private String traceId;

    public static <T> ApiResp<T> ok(T data) {
        return ApiResp.<T>builder()
                .code("OK")
                .message("success")
                .data(data)
                .traceId(java.util.UUID.randomUUID().toString().replace("-", ""))
                .build();
    }

    public static <T> ApiResp<T> ok(T data, String traceId) {
        return ApiResp.<T>builder()
                .code("OK")
                .message("success")
                .data(data)
                .traceId(traceId)
                .build();
    }

    public static <T> ApiResp<T> error(String code, String message) {
        return ApiResp.<T>builder()
                .code(code)
                .message(message)
                .traceId(java.util.UUID.randomUUID().toString().replace("-", ""))
                .build();
    }

    public static <T> ApiResp<T> error(String code, String message, String traceId) {
        return ApiResp.<T>builder()
                .code(code)
                .message(message)
                .traceId(traceId)
                .build();
    }

    public boolean isOk() {
        return "OK".equals(code);
    }

    public boolean isDuplicate() {
        return "DUPLICATE".equals(code);
    }
}
