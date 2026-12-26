package com.nexuswork.workspace.repository;

import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.workspace.domain.WorkspaceMemberEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 멤버십 및 RBAC 역할 검증용 JPA 리포지토리.
 */
public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMemberEntity, Long> {

    Optional<WorkspaceMemberEntity> findByWorkspaceIdAndUserId(Long workspaceId, Long userId);

    boolean existsByWorkspaceIdAndUserId(Long workspaceId, Long userId);

    long countByWorkspaceIdAndRole(Long workspaceId, WorkspaceRole role);
}
