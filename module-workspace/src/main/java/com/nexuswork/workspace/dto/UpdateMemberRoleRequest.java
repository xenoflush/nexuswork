package com.nexuswork.workspace.dto;

import com.nexuswork.common.security.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 멤버의 RBAC 역할을 변경하는 요청 DTO.
 */
public record UpdateMemberRoleRequest(
        @NotNull(message = "변경할 역할은 필수입니다.")
        WorkspaceRole role
) {
}
