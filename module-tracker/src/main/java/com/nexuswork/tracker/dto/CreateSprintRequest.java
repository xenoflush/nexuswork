package com.nexuswork.tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 신규 스프린트 생성 요청 DTO.
 */
public record CreateSprintRequest(
        @NotBlank(message = "스프린트 이름은 필수입니다.")
        @Size(min = 2, max = 120)
        String name,

        @Size(max = 500)
        String goal,

        LocalDate startDate,
        LocalDate endDate
) {
}
