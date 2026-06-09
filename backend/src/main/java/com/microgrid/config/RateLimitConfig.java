package com.microgrid.config;

import com.microgrid.common.ErrorCode;
import com.microgrid.common.Result;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * API限流配置
 * 基于令牌桶算法实现简单的API限流
 */
@Slf4j
@Configuration
public class RateLimitConfig {

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilter() {
        FilterRegistrationBean<RateLimitFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new RateLimitFilter());
        registrationBean.addUrlPatterns("/api/*");
        registrationBean.setOrder(1);
        return registrationBean;
    }

    /**
     * 限流过滤器
     */
    @Slf4j
    public static class RateLimitFilter implements Filter {
        
        // IP请求计数器
        private final Map<String, RateLimitBucket> ipBuckets = new ConcurrentHashMap<>();
        
        // 全局配置
        private static final int DEFAULT_REQUESTS_PER_SECOND = 100;  // 每秒最大请求数
        private static final int LOGIN_REQUESTS_PER_MINUTE = 10;     // 登录接口每分钟最大请求数
        private static final int WRITE_REQUESTS_PER_SECOND = 20;     // 写操作每秒最大请求数
        
        // 清理间隔（毫秒）
        private static final long CLEANUP_INTERVAL = 60000;
        private long lastCleanupTime = System.currentTimeMillis();

        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            
            HttpServletRequest httpRequest = (HttpServletRequest) request;
            HttpServletResponse httpResponse = (HttpServletResponse) response;
            
            String clientIp = getClientIp(httpRequest);
            String path = httpRequest.getRequestURI();
            String method = httpRequest.getMethod();
            
            // 定期清理过期的桶
            cleanupExpiredBuckets();
            
            // 获取或创建限流桶
            RateLimitBucket bucket = ipBuckets.computeIfAbsent(clientIp, k -> new RateLimitBucket());
            
            // 根据不同接口应用不同限流策略
            boolean allowed;
            String limitType;
            
            if (path.contains("/auth/login")) {
                // 登录接口：更严格的限流
                allowed = bucket.tryAcquireLogin();
                limitType = "login";
            } else if ("POST".equals(method) || "PUT".equals(method) || "DELETE".equals(method)) {
                // 写操作：中等限流
                allowed = bucket.tryAcquireWrite();
                limitType = "write";
            } else {
                // 读操作：宽松限流
                allowed = bucket.tryAcquireRead();
                limitType = "read";
            }
            
            if (!allowed) {
                log.warn("API限流触发: IP={}, Path={}, Type={}", clientIp, path, limitType);
                sendRateLimitResponse(httpResponse);
                return;
            }
            
            chain.doFilter(request, response);
        }
        
        private String getClientIp(HttpServletRequest request) {
            String ip = request.getHeader("X-Forwarded-For");
            if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getHeader("X-Real-IP");
            }
            if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getRemoteAddr();
            }
            // 多个代理时取第一个IP
            if (ip != null && ip.contains(",")) {
                ip = ip.split(",")[0].trim();
            }
            return ip;
        }
        
        private void sendRateLimitResponse(HttpServletResponse response) throws IOException {
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            Result<?> result = Result.error(ErrorCode.RESOURCE_BUSY.getCode(), "请求过于频繁，请稍后重试");
            response.getWriter().write(new ObjectMapper().writeValueAsString(result));
        }
        
        private void cleanupExpiredBuckets() {
            long now = System.currentTimeMillis();
            if (now - lastCleanupTime > CLEANUP_INTERVAL) {
                ipBuckets.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
                lastCleanupTime = now;
            }
        }
    }

    /**
     * 限流桶
     * 使用滑动窗口计数器实现
     */
    public static class RateLimitBucket {
        private final AtomicInteger readCount = new AtomicInteger(0);
        private final AtomicInteger writeCount = new AtomicInteger(0);
        private final AtomicInteger loginCount = new AtomicInteger(0);
        
        private volatile long readWindowStart = System.currentTimeMillis();
        private volatile long writeWindowStart = System.currentTimeMillis();
        private volatile long loginWindowStart = System.currentTimeMillis();
        private volatile long lastAccessTime = System.currentTimeMillis();
        
        private static final int READ_LIMIT = 100;   // 每秒读请求限制
        private static final int WRITE_LIMIT = 20;   // 每秒写请求限制
        private static final int LOGIN_LIMIT = 10;   // 每分钟登录请求限制
        
        public boolean tryAcquireRead() {
            return tryAcquire(readCount, 1000, READ_LIMIT, () -> readWindowStart, v -> readWindowStart = v);
        }
        
        public boolean tryAcquireWrite() {
            return tryAcquire(writeCount, 1000, WRITE_LIMIT, () -> writeWindowStart, v -> writeWindowStart = v);
        }
        
        public boolean tryAcquireLogin() {
            return tryAcquire(loginCount, 60000, LOGIN_LIMIT, () -> loginWindowStart, v -> loginWindowStart = v);
        }
        
        private boolean tryAcquire(AtomicInteger counter, long windowMs, int limit,
                                   java.util.function.Supplier<Long> getWindowStart,
                                   java.util.function.Consumer<Long> setWindowStart) {
            long now = System.currentTimeMillis();
            lastAccessTime = now;
            
            // 检查是否需要重置窗口
            if (now - getWindowStart.get() > windowMs) {
                synchronized (this) {
                    if (now - getWindowStart.get() > windowMs) {
                        counter.set(0);
                        setWindowStart.accept(now);
                    }
                }
            }
            
            // 尝试获取令牌
            int current = counter.incrementAndGet();
            return current <= limit;
        }
        
        public boolean isExpired(long now) {
            // 5分钟无访问则过期
            return now - lastAccessTime > 300000;
        }
    }
}
