package com.nexuswork.workspace.dto;

import com.nexuswork.common.security.WorkspaceRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스에 기존 사용자를 이메일로 초대/추가하는 요청 DTO.
 */
public record AddWorkspaceMemberRequest(
        @NotBlank(message = "초대할 사용자 이메일은 필수입니다.")
        @Email
        String email,

        @NotNull(message = "역할 지정은 필수입니다.")
        WorkspaceRole role
) {
}
