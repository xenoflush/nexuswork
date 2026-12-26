package com.nexuswork.workspace.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: JWT 서명 키 및 액세스·리프레시 토큰 만료 시간을 외부 설정에서 바인딩한다.
 */
@ConfigurationProperties(prefix = "nexuswork.jwt")
public record JwtProperties(
        String secret,
        long accessExpirationMs,
        long refreshExpirationMs
) {
}
