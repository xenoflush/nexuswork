package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueRelationType;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.StatusCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: Task 관리 고도화(라벨, 체크리스트, 서브태스크, 블로킹 의존성, 내 작업 뷰) 요청·응답 DTO 모음.
 */
public final class TaskEnhancementDtos {

    private TaskEnhancementDtos() {
    }

    public record CreateLabelRequest(
            @NotBlank(message = "라벨 이름은 필수입니다.")
            @Size(min = 1, max = 40)
            String name,

            @Size(max = 16)
            String color
    ) {
    }

    public record LabelResponse(
            Long id,
            String name,
            String color
    ) {
    }

    public record IssueLabelMappingRow(
            Long issueId,
            Long labelId,
            String name,
            String color
    ) {
    }

    public record CreateChecklistItemRequest(
            @NotBlank(message = "체크리스트 항목 내용은 필수입니다.")
            @Size(min = 1, max = 255)
            String title
    ) {
    }

    public record ChecklistItemResponse(
            Long id,
            Long issueId,
            String title,
            boolean completed,
            int sortOrder
    ) {
    }

    public record SetParentIssueRequest(
            Long parentIssueId
    ) {
    }

    public record CreateIssueRelationRequest(
            @NotNull(message = "대상 이슈 ID는 필수입니다.")
            Long targetIssueId,

            @NotNull(message = "관계 유형은 필수입니다.")
            IssueRelationType relationType
    ) {
    }

    public record IssueRelationResponse(
            Long id,
            IssueRelationType relationType,
            String direction,
            Long relatedIssueId,
            String relatedIssueKey,
            String relatedTitle,
            StatusCategory relatedStatusCategory,
            String relatedStatusName,
            String relatedStatusColor
    ) {
    }

    public record SubtaskItemResponse(
            Long id,
            String issueKey,
            IssueType issueType,
            IssuePriority priority,
            Long statusId,
            String statusName,
            StatusCategory statusCategory,
            String statusColor,
            String title,
            String assigneeName
    ) {
    }

    public record IssueTaskOverviewRow(
            Long issueId,
            LocalDate startDate,
            LocalDate dueDate,
            long subtaskTotal,
            long subtaskDone,
            long checklistTotal,
            long checklistDone,
            long openBlockerCount
    ) {
    }

    public record IssueTaskOverviewResponse(
            Long issueId,
            LocalDate startDate,
            LocalDate dueDate,
            long subtaskTotal,
            long subtaskDone,
            long checklistTotal,
            long checklistDone,
            long openBlockerCount,
            List<LabelResponse> labels
    ) {
    }

    public record IssueTaskPanelResponse(
            Long issueId,
            Long parentIssueId,
            LocalDate startDate,
            LocalDate dueDate,
            List<LabelResponse> labels,
            List<ChecklistItemResponse> checklists,
            List<SubtaskItemResponse> subtasks,
            List<IssueRelationResponse> relations
    ) {
    }

    public record MyTaskItemRow(
            Long id,
            Long projectId,
            String projectKey,
            String issueKey,
            IssueType issueType,
            IssuePriority priority,
            Long statusId,
            String statusName,
            StatusCategory statusCategory,
            String statusColor,
            String title,
            LocalDate startDate,
            LocalDate dueDate,
            long checklistTotal,
            long checklistDone,
            long openBlockerCount
    ) {
    }

    public record MyTaskItemResponse(
            Long id,
            Long projectId,
            String projectKey,
            String issueKey,
            IssueType issueType,
            IssuePriority priority,
            Long statusId,
            String statusName,
            StatusCategory statusCategory,
            String statusColor,
            String title,
            LocalDate startDate,
            LocalDate dueDate,
            boolean overdue,
            long checklistTotal,
            long checklistDone,
            long openBlockerCount,
            List<LabelResponse> labels
    ) {
    }
}
