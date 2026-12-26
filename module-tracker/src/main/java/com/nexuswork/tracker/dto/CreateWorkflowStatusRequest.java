package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.StatusCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 내 커스텀 칸반/워크플로우 상태 컬럼을 추가하기 위한 요청 DTO.
 */
public record CreateWorkflowStatusRequest(
        @NotBlank(message = "상태 이름은 필수입니다.")
        @Size(min = 1, max = 60)
        String name,

        @NotNull(message = "상태 카테고리는 필수입니다.")
        StatusCategory category,

        @Size(max = 16)
        String color
) {
}
