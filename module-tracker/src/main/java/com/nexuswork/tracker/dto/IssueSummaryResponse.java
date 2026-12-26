package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.StatusCategory;
import java.time.Instant;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 보드·백로그 목록 화면에 N+1 없이 단일 쿼리로 렌더링할 이슈 요약 DTO.
 */
public record IssueSummaryResponse(
        Long id,
        Long workspaceId,
        Long projectId,
        String issueKey,
        IssueType issueType,
        IssuePriority priority,
        Long statusId,
        String statusName,
        StatusCategory statusCategory,
        String statusColor,
        Long sprintId,
        String sprintName,
        Long parentIssueId,
        String title,
        String descriptionText,
        Long reporterId,
        String reporterName,
        Long assigneeId,
        String assigneeName,
        String assigneeAvatarColor,
        Integer storyPoints,
        String rankKey,
        long commentCount,
        long version,
        Instant updatedAt
) {
}
