package com.infr.fourpower.interceptor;

import com.infr.crypto.common.error.CryptoException;
import com.infr.crypto.common.error.ErrorCode;
import com.infr.fourpower.annotation.FourPowerCheck;
import com.infr.fourpower.constant.RbacAction;
import com.infr.fourpower.constant.RbacRole;
import com.infr.fourpower.service.FourPowerService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 越权拦截器 — 接口层注解拦截（详设 §7.2）
 * <p>
 * 三层越权拦截之一：
 * <ol>
 *   <li>接口层注解 — 本拦截器，检查 {@link FourPowerCheck} 注解</li>
 *   <li>服务间 mTLS — gRPC 调用双向证书认证</li>
 *   <li>数据库最小权限 — 数据库账户仅授予最小必要权限</li>
 * </ol>
 * <p>
 * 从请求头提取 userId 和 role，校验是否有注解指定操作的权限。
 * 未授权 → 100% 拒绝 → 抛出 PERMISSION_DENIED
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FourPowerInterceptor implements HandlerInterceptor {

    private final FourPowerService fourPowerService;

    /** 请求头：用户 ID */
    private static final String HEADER_USER_ID = "X-User-Id";
    /** 请求头：角色 */
    private static final String HEADER_ROLE = "X-User-Role";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        // 检查方法上是否有 @FourPowerCheck 注解
        FourPowerCheck check = handlerMethod.getMethodAnnotation(FourPowerCheck.class);
        if (check == null) {
            return true;
        }

        // 从请求头提取用户信息（实际应由网关/认证中心注入）
        String userId = request.getHeader(HEADER_USER_ID);
        String roleStr = request.getHeader(HEADER_ROLE);

        if (userId == null || userId.isBlank()) {
            log.warn("[越权拦截] 缺少用户标识: uri={}, method={}", request.getRequestURI(), request.getMethod());
            throw new CryptoException(ErrorCode.AUTH_FAILED, "缺少用户标识 " + HEADER_USER_ID);
        }

        if (roleStr == null || roleStr.isBlank()) {
            log.warn("[越权拦截] 缺少角色信息: uri={}, userId={}", request.getRequestURI(), userId);
            throw new CryptoException(ErrorCode.AUTH_FAILED, "缺少角色信息 " + HEADER_ROLE);
        }

        RbacRole role;
        try {
            role = RbacRole.valueOf(roleStr);
        } catch (IllegalArgumentException e) {
            log.warn("[越权拦截] 无效角色: uri={}, userId={}, role={}", request.getRequestURI(), userId, roleStr);
            throw new CryptoException(ErrorCode.AUTH_FAILED, "无效角色: " + roleStr);
        }

        RbacAction action = check.action();
        String resourceType = check.resourceType();

        // 执行权限校验 — 100% 拒绝未授权组合
        fourPowerService.checkPermission(userId, role, action, resourceType);

        log.debug("[权限校验通过] userId={}, role={}, action={}, resource={}, uri={}",
                userId, role, action, resourceType, request.getRequestURI());

        return true;
    }
}
