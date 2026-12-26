package com.nexuswork.workspace.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.workspace.domain.WorkspaceMemberEntity;
import com.nexuswork.workspace.repository.WorkspaceMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 타 도메인 모듈이 워크스페이스 멤버십 및 최소 요구 권한을 일관되게 검증할 수 있도록 인가 포트를 구현한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceAccessControlService implements AccessControlPort {

    private final WorkspaceMemberRepository memberRepository;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자가 워크스페이스에서 최소 요구 권한 이상을 갖는지 검증하고 미충족 시 403 예외를 발생시킨다.
     */
    @Override
    @Transactional(readOnly = true)
    public WorkspaceRole requireWorkspaceRole(Long workspaceId, Long userId, WorkspaceRole minimumRole) {
        WorkspaceMemberEntity member = memberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> {
                    log.warn("Workspace access denied (not a member): workspaceId={}, userId={}", workspaceId, userId);
                    return new BusinessException(ErrorCode.FORBIDDEN);
                });

        if (!member.getRole().covers(minimumRole)) {
            log.warn("Insufficient workspace role: workspaceId={}, userId={}, role={}, required={}",
                    workspaceId, userId, member.getRole(), minimumRole);
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return member.getRole();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자가 해당 워크스페이스 소속 멤버인지 boolean으로 반환한다.
     */
    @Override
    @Transactional(readOnly = true)
    public boolean isWorkspaceMember(Long workspaceId, Long userId) {
        return memberRepository.existsByWorkspaceIdAndUserId(workspaceId, userId);
    }
}
