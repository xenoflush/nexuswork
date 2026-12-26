package com.nexuswork.tracker.dto;

import java.time.LocalDate;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 스프린트 시작 또는 종료 시 기간 및 미완료 이슈 이관 대상을 지정하는 요청 DTO.
 */
public record SprintLifecycleRequest(
        LocalDate startDate,
        LocalDate endDate,
        Long moveIncompleteToSprintId
) {
}
