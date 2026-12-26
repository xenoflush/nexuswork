package com.nexuswork.tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 신규 트래커 프로젝트 생성 요청 DTO.
 */
public record CreateProjectRequest(
        @NotBlank(message = "프로젝트 키는 필수입니다.")
        @Pattern(regexp = "^[A-Z][A-Z0-9]{1,9}$", message = "프로젝트 키는 영문 대문자로 시작하는 2~10자 대문자/숫자여야 합니다.")
        String projectKey,

        @NotBlank(message = "프로젝트 이름은 필수입니다.")
        @Size(min = 2, max = 120)
        String name,

        @Size(max = 500)
        String description
) {
}
