package com.nexuswork.tracker.dto;

import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.StatusCategory;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 대시보드 통계 차트, 필터 테이블 및 WBS Gantt-Chart 조회용 DTO 모음.
 */
public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record DashboardIssueRow(
            Long id,
            Long workspaceId,
            Long projectId,
            String projectKey,
            String projectName,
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
            Long reporterId,
            String reporterName,
            Long assigneeId,
            String assigneeName,
            String assigneeAvatarColor,
            LocalDate startDate,
            LocalDate dueDate,
            Integer storyPoints,
            long subtaskTotal,
            long subtaskDone,
            long checklistTotal,
            long checklistDone,
            long openBlockerCount,
            long commentCount,
            boolean watching,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record BlockerEdgeRow(
            Long sourceIssueId,
            Long targetIssueId
    ) {
    }

    public record AssigneeStatItem(
            Long userId,
            String displayName,
            String avatarColor,
            long count,
            long openCount,
            long doneCount,
            double percentage
    ) {
    }

    public record StatusStatItem(
            StatusCategory category,
            String statusName,
            String color,
            long count,
            double percentage
    ) {
    }

    public record ResolutionTrendPoint(
            LocalDate date,
            long resolvedCount,
            double avgResolutionDays
    ) {
    }

    public record DashboardIssueItem(
            Long id,
            Long projectId,
            String projectKey,
            String projectName,
            String issueKey,
            IssueType issueType,
            IssuePriority priority,
            Long statusId,
            String statusName,
            StatusCategory statusCategory,
            String statusColor,
            String sprintName,
            Long parentIssueId,
            String title,
            Long reporterId,
            String reporterName,
            Long assigneeId,
            String assigneeName,
            String assigneeAvatarColor,
            LocalDate startDate,
            LocalDate dueDate,
            int progressPercent,
            long subtaskTotal,
            long subtaskDone,
            long checklistTotal,
            long checklistDone,
            long openBlockerCount,
            long commentCount,
            boolean watching,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record DashboardSummaryResponse(
            long totalCount,
            long openCount,
            long inProgressCount,
            long doneCount,
            long overdueCount,
            List<AssigneeStatItem> assigneeStats,
            List<StatusStatItem> statusStats,
            List<ResolutionTrendPoint> resolutionTrend,
            List<DashboardIssueItem> assignedToMe,
            List<DashboardIssueItem> inProgressByMe,
            List<DashboardIssueItem> watchedIssues,
            List<DashboardIssueItem> allIssues
    ) {
    }

    public record WbsGanttItemResponse(
            Long id,
            Long projectId,
            String projectKey,
            String projectName,
            String issueKey,
            IssueType issueType,
            IssuePriority priority,
            Long statusId,
            String statusName,
            StatusCategory statusCategory,
            String statusColor,
            Long parentIssueId,
            String title,
            String reporterName,
            Long assigneeId,
            String assigneeName,
            String assigneeAvatarColor,
            LocalDate startDate,
            LocalDate dueDate,
            int progressPercent,
            long subtaskTotal,
            long subtaskDone,
            long checklistTotal,
            long checklistDone,
            long openBlockerCount,
            List<Long> blockerIssueIds,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
