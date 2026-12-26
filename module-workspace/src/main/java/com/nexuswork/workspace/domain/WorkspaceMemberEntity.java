package com.nexuswork.workspace.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
import com.nexuswork.common.security.WorkspaceRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 소속 사용자와 RBAC 역할(ADMIN/MEMBER/VIEWER) 매핑 엔티티.
 */
@Getter
@Entity
@Table(
        name = "workspace_member",
        uniqueConstraints = @UniqueConstraint(name = "uk_workspace_member", columnNames = {"workspace_id", "user_id"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkspaceMemberEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkspaceRole role;

    @Builder
    private WorkspaceMemberEntity(Long workspaceId, Long userId, WorkspaceRole role) {
        this.workspaceId = workspaceId;
        this.userId = userId;
        this.role = role;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버의 권한 역할을 변경한다.
     */
    public void changeRole(WorkspaceRole newRole) {
        role = newRole;
    }
}
