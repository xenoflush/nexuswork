package com.nexuswork.common.security;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: JWT 인증 필터를 통과한 현재 요청 사용자의 식별자와 표시 정보를 보관하는 불변 주체 모델.
 */
public record AuthenticatedUser(
        Long userId,
        String email,
        String displayName
) {
}
