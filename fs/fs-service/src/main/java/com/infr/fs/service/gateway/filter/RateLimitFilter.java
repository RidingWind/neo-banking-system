package com.infr.fs.service.gateway.filter;

import com.infr.fs.common.error.ErrorCode;
import com.infr.fs.common.error.FsException;
import com.infr.fs.service.config.FsProperties;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 限流过滤器（FS 详设 §4.7）
 * <p>
 * 基于令牌桶 + 单机构配额：
 * <ul>
 *   <li>全局令牌桶：控制 QPS</li>
 *   <li>单机构配额：maxConcurrentTasksPerOrg</li>
 *   <li>超出返回 429 RATE_LIMITED</li>
 * </ul>
 */
@Component
public class RateLimitFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    /** 全局令牌桶（简化：每秒补充 rateLimitPerOrg 个令牌） */
    private final TokenBucket globalBucket;
    /** 机构并发任务计数 */
    private final ConcurrentHashMap<String, AtomicLong> orgInflight = new ConcurrentHashMap<>();
    private final FsProperties props;

    public RateLimitFilter(FsProperties props) {
        this.props = props;
        this.globalBucket = new TokenBucket(props.getRateLimitPerOrg());
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        String orgId = resolveOrg(request);

        if (!globalBucket.tryAcquire()) {
            log.warn("限流触发 RATE_LIMITED, org={}, path={}", orgId, request.getRequestURI());
            sendError(servletResponse, ErrorCode.RATE_LIMITED);
            return;
        }

        AtomicLong counter = orgInflight.computeIfAbsent(orgId, k -> new AtomicLong(0));
        long inflight = counter.incrementAndGet();
        try {
            if (inflight > props.getMaxConcurrentTasksPerOrg()) {
                sendError(servletResponse, ErrorCode.RATE_LIMITED);
                return;
            }
            chain.doFilter(servletRequest, servletResponse);
        } finally {
            counter.decrementAndGet();
        }
    }

    private String resolveOrg(HttpServletRequest request) {
        String org = request.getHeader("X-Org-Id");
        return org != null ? org : "DEFAULT";
    }

    private void sendError(ServletResponse response, ErrorCode code) throws IOException {
        HttpServletResponse resp = (HttpServletResponse) response;
        resp.setStatus(code.httpStatus());
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"code\":\"" + code.code() + "\",\"message\":\"" + code.message() + "\"}");
    }

    /**
     * 简易令牌桶：容量 = 每秒速率，固定 1s 补桶。
     */
    static class TokenBucket {
        private final long capacity;
        private final AtomicLong tokens;
        private volatile long lastRefill;

        TokenBucket(long capacity) {
            this.capacity = capacity;
            this.tokens = new AtomicLong(capacity);
            this.lastRefill = System.currentTimeMillis();
        }

        synchronized boolean tryAcquire() {
            long now = System.currentTimeMillis();
            long elapsed = (now - lastRefill) / 1000;
            if (elapsed > 0) {
                long add = Math.min(capacity, tokens.get() + elapsed * capacity);
                tokens.set(add);
                lastRefill = now;
            }
            long t = tokens.get();
            if (t > 0) {
                tokens.decrementAndGet();
                return true;
            }
            return false;
        }
    }
}
