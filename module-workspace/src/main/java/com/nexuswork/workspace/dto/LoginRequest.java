package com.nexuswork.workspace.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이메일/비밀번호 기반 로그인 요청 페이로드.
 */
public record LoginRequest(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email
        String email,

        @NotBlank(message = "비밀번호는 필수입니다.")
        String password
) {
}
