package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 신규 작업 이슈 생성 요청 DTO.
 */
public record CreateIssueRequest(
        @NotBlank(message = "이슈 제목은 필수입니다.")
        @Size(min = 1, max = 255)
        String title,

        String descriptionText,
        IssueType issueType,
        IssuePriority priority,
        Long statusId,
        Long sprintId,
        Long parentIssueId,
        Long assigneeId,
        Integer storyPoints
) {
}
