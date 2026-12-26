package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈의 메타데이터·내용·담당자·스프린트·일정 및 낙관적 잠금 버전 수정 요청 DTO.
 */
public record UpdateIssueRequest(
        @Size(min = 1, max = 255)
        String title,

        String descriptionText,
        IssueType issueType,
        IssuePriority priority,
        Long assigneeId,
        Integer storyPoints,
        Long sprintId,
        Long expectedVersion,
        LocalDate startDate,
        LocalDate dueDate,
        boolean updateSchedule
) {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 기존 7개 인자 호출부와의 하위 호환성을 유지하는 보조 생성자.
     */
    public UpdateIssueRequest(
            String title,
            String descriptionText,
            IssueType issueType,
            IssuePriority priority,
            Long assigneeId,
            Integer storyPoints,
            Long sprintId
    ) {
        this(title, descriptionText, issueType, priority, assigneeId, storyPoints, sprintId, null, null, null, false);
    }
}
