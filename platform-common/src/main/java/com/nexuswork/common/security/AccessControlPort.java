package com.nexuswork.common.security;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 도메인 모듈 간 순환 참조 없이 워크스페이스 멤버십 및 역할 인가를 검증하기 위한 포트 인터페이스.
 */
public interface AccessControlPort {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자가 해당 워크스페이스에서 요구 권한 이상을 보유하는지 검증하고 미충족 시 403 예외를 던진다.
     */
    WorkspaceRole requireWorkspaceRole(Long workspaceId, Long userId, WorkspaceRole minimumRole);

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자가 해당 워크스페이스 소속 멤버인지 여부를 반환한다.
     */
    boolean isWorkspaceMember(Long workspaceId, Long userId);
}
