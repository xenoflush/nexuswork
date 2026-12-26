package com.nexuswork.common.security;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 내 사용자 권한 계층(ADMIN > MEMBER > VIEWER)을 정의한다.
 */
@Getter
@RequiredArgsConstructor
public enum WorkspaceRole {

    VIEWER(1),
    MEMBER(2),
    ADMIN(3);

    private final int level;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 역할이 요구되는 최소 권한 수준 이상인지 판별한다.
     */
    public boolean covers(WorkspaceRole requiredRole) {
        return level >= requiredRole.level;
    }
}
