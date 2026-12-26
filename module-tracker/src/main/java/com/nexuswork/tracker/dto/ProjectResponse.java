package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.StatusCategory;
import java.time.Instant;
import java.util.List;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 메타 정보와 워크플로우 상태 컬럼 목록을 함께 반환하는 응답 DTO.
 */
public record ProjectResponse(
        Long id,
        Long workspaceId,
        String projectKey,
        String name,
        String description,
        Long leadUserId,
        List<WorkflowStatusResponse> statuses,
        Instant createdAt
) {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 칸반 컬럼 및 상태 정보를 표현하는 응답 DTO.
     */
    public record WorkflowStatusResponse(
            Long id,
            String name,
            StatusCategory category,
            int sortOrder,
            String color
    ) {
    }
}
