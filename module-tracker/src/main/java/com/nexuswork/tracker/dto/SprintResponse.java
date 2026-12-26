package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.SprintState;
import java.time.LocalDate;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 스프린트 상세 및 상태 정보를 반환하는 응답 DTO.
 */
public record SprintResponse(
        Long id,
        Long projectId,
        String name,
        String goal,
        SprintState state,
        LocalDate startDate,
        LocalDate endDate
) {
}
