package com.nexuswork.workspace.security;

import com.nexuswork.common.security.AuthenticatedUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: HMAC-SHA256 기반 JWT 액세스/리프레시 토큰 발급 및 서명·만료 검증을 수행한다.
 */
@Slf4j
@Component
public class JwtTokenProvider {

    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_NAME = "name";
    private static final String CLAIM_TYPE = "type";
    private static final String TYPE_ACCESS = "ACCESS";
    private static final String TYPE_REFRESH = "REFRESH";

    private final SecretKey secretKey;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 설정된 시크릿 문자열로부터 HMAC 서명 키를 초기화한다.
     */
    public JwtTokenProvider(JwtProperties properties) {
        byte[] keyBytes = properties.secret().getBytes(StandardCharsets.UTF_8);
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessExpirationMs = properties.accessExpirationMs();
        this.refreshExpirationMs = properties.refreshExpirationMs();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자 인증 주체를 기반으로 액세스 토큰을 생성한다.
     */
    public String generateAccessToken(AuthenticatedUser user) {
        return buildToken(user, TYPE_ACCESS, accessExpirationMs);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 토큰 재발급을 위한 리프레시 토큰을 생성한다.
     */
    public String generateRefreshToken(AuthenticatedUser user) {
        return buildToken(user, TYPE_REFRESH, refreshExpirationMs);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 액세스 토큰을 검증하고 AuthenticatedUser 주체를 추출한다.
     */
    public AuthenticatedUser parseAccessToken(String token) {
        return parseTokenByType(token, TYPE_ACCESS);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 리프레시 토큰을 검증하고 AuthenticatedUser 주체를 추출한다.
     */
    public AuthenticatedUser parseRefreshToken(String token) {
        return parseTokenByType(token, TYPE_REFRESH);
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 리프레시 토큰 만료 시간(밀리초)을 반환한다.
     */
    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    private String buildToken(AuthenticatedUser user, String tokenType, long expirationMs) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(user.userId()))
                .claim(CLAIM_EMAIL, user.email())
                .claim(CLAIM_NAME, user.displayName())
                .claim(CLAIM_TYPE, tokenType)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    private AuthenticatedUser parseTokenByType(String token, String expectedType) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String tokenType = claims.get(CLAIM_TYPE, String.class);
            if (!expectedType.equals(tokenType)) {
                return null;
            }
            Long userId = Long.parseLong(claims.getSubject());
            String email = claims.get(CLAIM_EMAIL, String.class);
            String displayName = claims.get(CLAIM_NAME, String.class);
            return new AuthenticatedUser(userId, email, displayName);
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Invalid or expired JWT token: reason={}", ex.getMessage());
            return null;
        }
    }
}
