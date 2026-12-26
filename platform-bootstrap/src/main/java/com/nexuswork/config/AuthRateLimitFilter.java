package com.nexuswork.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Date: 2026-12-26
 * Author: JaeHwan
 * Purpose: 인증 및 Webhook 공개 엔드포인트에 IP 기반 슬라이딩 윈도우 Rate Limiting을 적용하여 무차별 대입 공격을 차단한다.
 */
@Slf4j
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_SECONDS = 60L;

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int maxRequestsPerMinute;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 설정값 기반 Rate Limit 필터를 초기화한다.
     */
    public AuthRateLimitFilter(
            ObjectMapper objectMapper,
            @Value("${nexuswork.rate-limit.enabled:true}") boolean enabled,
            @Value("${nexuswork.rate-limit.auth-per-minute:30}") int maxRequestsPerMinute
    ) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.maxRequestsPerMinute = maxRequestsPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String uri = request.getRequestURI();
        return !(uri.equals("/api/v1/auth/login")
                || uri.equals("/api/v1/auth/register")
                || uri.equals("/api/v1/auth/refresh")
                || uri.startsWith("/api/v1/webhooks/github/"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String key = resolveClientKey(request);
        long nowEpoch = Instant.now().getEpochSecond();

        WindowCounter bucket = counters.compute(key, (k, existing) -> {
            if (existing == null || nowEpoch - existing.windowStartEpoch() >= WINDOW_SECONDS) {
                return new WindowCounter(nowEpoch, new AtomicInteger(1));
            }
            existing.count().incrementAndGet();
            return existing;
        });

        if (bucket.count().get() > maxRequestsPerMinute) {
            log.warn("Rate limit exceeded: key={}, path={}, count={}",
                    key, request.getRequestURI(), bucket.count().get());
            response.setStatus(ErrorCode.TOO_MANY_REQUESTS.getStatus().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Retry-After", String.valueOf(WINDOW_SECONDS));
            objectMapper.writeValue(
                    response.getWriter(),
                    ApiResponse.fail(
                            ErrorCode.TOO_MANY_REQUESTS.getCode(),
                            ErrorCode.TOO_MANY_REQUESTS.getDefaultMessage(),
                            null
                    )
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 만료된 Rate Limit 카운터 버킷을 주기적으로 제거해 메모리 누수를 방지한다.
     */
    @Scheduled(fixedDelay = 60_000L)
    public void evictExpiredCounters() {
        long cutoff = Instant.now().getEpochSecond() - WINDOW_SECONDS;
        counters.entrySet().removeIf(entry -> entry.getValue().windowStartEpoch() < cutoff);
    }

    private String resolveClientKey(HttpServletRequest request) {
        String remoteIp = request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
        String routeGroup = request.getRequestURI().startsWith("/api/v1/webhooks/") ? "webhook" : "auth";
        return routeGroup + ":" + remoteIp;
    }

    private record WindowCounter(long windowStartEpoch, AtomicInteger count) {
    }
}
