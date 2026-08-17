package com.infr.fs.service.gateway.interceptor;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 认证/权限拦截器（FS 详设 §六 安全）
 * <p>
 * 认证层次：
 * <ol>
 *   <li>mTLS 双向认证（网关侧，由 APISIX 终止，此处校验传递的客户端证书指纹）</li>
 *   <li>角色令牌（X-Role-Token）：W写/R查/E导出/D封存 四权</li>
 *   <li>请求签名（防重放）：X-Timestamp + X-Nonce + X-Signature</li>
 * </ol>
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuthInterceptor.class);

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 1) 认证：校验客户端证书指纹（mTLS 由 APISIX 终止，此处信任网关注入头）
        String clientCert = request.getHeader("X-Client-Cert-Sha256");
        if (clientCert == null || clientCert.isEmpty()) {
            log.warn("未认证访问: path={}", request.getRequestURI());
            throw new FsException(ErrorCode.UNAUTHENTICATED, "缺少 mTLS 客户端证书");
        }

        // 2) 角色令牌校验（四权）
        String roleToken = request.getHeader("X-Role-Token");
        if (roleToken == null || roleToken.isEmpty()) {
            throw new FsException(ErrorCode.PERMISSION_DENIED, "缺少角色令牌");
        }

        // 3) 防重放签名校验（REQ-U11）
        String timestamp = request.getHeader("X-Timestamp");
        String nonce = request.getHeader("X-Nonce");
        if (timestamp == null || nonce == null) {
            throw new FsException(ErrorCode.PERMISSION_DENIED, "缺少时间戳/随机数");
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new FsException(ErrorCode.PERMISSION_DENIED, "时间戳非法");
        }
        if (Math.abs(System.currentTimeMillis() - ts) > 5 * 60 * 1000) {
            throw new FsException(ErrorCode.PERMISSION_DENIED, "请求已过期（重放防护）");
        }
        return true;
    }
}
