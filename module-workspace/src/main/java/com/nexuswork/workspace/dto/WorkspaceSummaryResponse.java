package com.nexuswork.workspace.dto;

import com.nexuswork.common.security.WorkspaceRole;
import java.time.Instant;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 로그인 사용자가 소속된 워크스페이스 목록을 단일 조인 쿼리로 조회하기 위한 DTO 프로젝션.
 */
public record WorkspaceSummaryResponse(
        Long id,
        String slug,
        String name,
        String description,
        WorkspaceRole myRole,
        long memberCount,
        Instant createdAt
) {
}
