package com.nexuswork.workspace.dto;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 인증 성공 시 액세스·리프레시 토큰과 사용자 프로필 정보를 반환하는 응답 DTO.
 */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        UserProfileResponse user
) {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 민감정보를 제외한 공개 사용자 프로필 정보 레코드.
     */
    public record UserProfileResponse(
            Long id,
            String email,
            String displayName,
            String avatarColor
    ) {
    }
}
