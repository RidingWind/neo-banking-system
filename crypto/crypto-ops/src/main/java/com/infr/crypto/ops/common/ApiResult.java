package com.infr.crypto.ops.common;

import com.infr.crypto.common.error.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应结构（详设 §9.2 统一响应格式）。
 * <p>
 * 所有 REST 接口返回此结构，包含业务错误码、HTTP 状态、消息及数据体。
 *
 * @param <T> 数据体类型
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiResult<T> {

    /** 业务错误码 */
    private String code;

    /** HTTP 状态码 */
    private int status;

    /** 描述消息 */
    private String message;

    /** 数据体 */
    private T data;

    /**
     * 构建成功响应。
     *
     * @param data 数据体
     * @param <T>  数据类型
     * @return 统一响应
     */
    public static <T> ApiResult<T> ok(T data) {
        return ApiResult.<T>builder()
                .code(ErrorCode.OK.code())
                .status(ErrorCode.OK.httpStatus())
                .message(ErrorCode.OK.message())
                .data(data)
                .build();
    }

    /**
     * 构建成功响应（无数据体）。
     *
     * @param <T> 数据类型
     * @return 统一响应
     */
    public static <T> ApiResult<T> ok() {
        return ok(null);
    }

    /**
     * 根据错误码构建失败响应。
     *
     * @param errorCode 错误码
     * @param <T>       数据类型
     * @return 统一响应
     */
    public static <T> ApiResult<T> error(ErrorCode errorCode) {
        return ApiResult.<T>builder()
                .code(errorCode.code())
                .status(errorCode.httpStatus())
                .message(errorCode.message())
                .data(null)
                .build();
    }

    /**
     * 根据错误码和自定义消息构建失败响应。
     *
     * @param errorCode 错误码
     * @param detail    详细消息
     * @param <T>       数据类型
     * @return 统一响应
     */
    public static <T> ApiResult<T> error(ErrorCode errorCode, String detail) {
        return ApiResult.<T>builder()
                .code(errorCode.code())
                .status(errorCode.httpStatus())
                .message(detail != null ? errorCode.message() + ": " + detail : errorCode.message())
                .data(null)
                .build();
    }
}
