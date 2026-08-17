package com.infr.fourpower.annotation;

import com.infr.fourpower.constant.RbacAction;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 四权分离权限校验注解（详设 §7.2）
 * <p>
 * 标注在 Controller 方法上，由 {@link com.infr.fourpower.interceptor.FourPowerInterceptor} 拦截校验。
 * <p>
 * 用法示例：
 * <pre>{@code
 * @FourPowerCheck(action = RbacAction.W, resourceType = "KEY")
 * @PostMapping("/keys")
 * public Result createKey(@RequestBody KeyRequest req) { ... }
 * }</pre>
 * <p>
 * 三层越权拦截之一：接口层注解 + 服务间 mTLS + 数据库最小权限
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FourPowerCheck {

    /**
     * 需要的操作权限（W/R/E/D）
     */
    RbacAction action();

    /**
     * 资源类型（如 KEY, CERT, AUDIT_LOG, FILE 等）
     */
    String resourceType() default "DEFAULT";
}
