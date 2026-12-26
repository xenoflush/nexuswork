package com.nexuswork.workspace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 신규 워크스페이스 생성 요청 DTO.
 */
public record CreateWorkspaceRequest(
        @NotBlank(message = "워크스페이스 슬러그는 필수입니다.")
        @Pattern(regexp = "^[a-z0-9-]{2,40}$", message = "슬러그는 영문 소문자, 숫자, 하이픈 2~40자만 허용됩니다.")
        String slug,

        @NotBlank(message = "워크스페이스 이름은 필수입니다.")
        @Size(min = 2, max = 120)
        String name,

        @Size(max = 500)
        String description
) {
}
