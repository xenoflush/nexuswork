package com.nexuswork.workspace.dto;

import com.nexuswork.common.security.WorkspaceRole;
import java.time.Instant;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 멤버 정보와 사용자 프로필을 함께 반환하는 응답 DTO.
 */
public record WorkspaceMemberResponse(
        Long memberId,
        Long userId,
        String email,
        String displayName,
        String avatarColor,
        WorkspaceRole role,
        Instant joinedAt
) {
}
