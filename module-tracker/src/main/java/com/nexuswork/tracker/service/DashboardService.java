package com.nexuswork.tracker.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.dto.DashboardDtos.AssigneeStatItem;
import com.nexuswork.tracker.dto.DashboardDtos.BlockerEdgeRow;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardIssueItem;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardIssueRow;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardSummaryResponse;
import com.nexuswork.tracker.dto.DashboardDtos.ResolutionTrendPoint;
import com.nexuswork.tracker.dto.DashboardDtos.StatusStatItem;
import com.nexuswork.tracker.dto.DashboardDtos.WbsGanttItemResponse;
import com.nexuswork.tracker.mapper.DashboardQueryMapper;
import com.nexuswork.tracker.repository.ProjectRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 대시보드 차트 통계(담당자 분포·상태별·해결 시간 추이), 필터 가젯 및 WBS Gantt-Chart 데이터를 집계한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final ZoneId SEOUL_ZONE = ZoneId.of("Asia/Seoul");
    private static final String UNASSIGNED_LABEL = "미배정";
    private static final String UNASSIGNED_COLOR = "#94A3B8";

    private final DashboardQueryMapper dashboardQueryMapper;
    private final ProjectRepository projectRepository;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 워크스페이스 또는 특정 프로젝트의 대시보드 차트·통계 및 사용자 맞춤 필터 목록을 반환한다.
     */
    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary(Long workspaceId, Long projectId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        if (projectId != null) {
            projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
        }

        List<DashboardIssueRow> rows = dashboardQueryMapper.selectWorkspaceDashboardIssues(
                workspaceId, projectId, actorId
        );
        LocalDate today = LocalDate.now(SEOUL_ZONE);

        long totalCount = rows.size();
        long openCount = 0L;
        long inProgressCount = 0L;
        long doneCount = 0L;
        long overdueCount = 0L;

        List<DashboardIssueItem> allIssues = new ArrayList<>(rows.size());
        List<DashboardIssueItem> assignedToMe = new ArrayList<>();
        List<DashboardIssueItem> inProgressByMe = new ArrayList<>();
        List<DashboardIssueItem> watchedIssues = new ArrayList<>();

        Map<String, AssigneeAccumulator> assigneeBuckets = new LinkedHashMap<>();
        Map<String, StatusAccumulator> statusBuckets = new LinkedHashMap<>();
        TreeMap<LocalDate, ResolutionAccumulator> resolutionBuckets = new TreeMap<>();

        for (DashboardIssueRow row : rows) {
            DashboardIssueItem item = toIssueItem(row);
            allIssues.add(item);

            if (row.statusCategory() == StatusCategory.DONE) {
                doneCount++;
                LocalDate resolvedDate = row.updatedAt().atZone(SEOUL_ZONE).toLocalDate();
                double durationDays = Math.max(0.1, Duration.between(row.createdAt(), row.updatedAt()).toHours() / 24.0);
                ResolutionAccumulator resAcc = resolutionBuckets.computeIfAbsent(
                        resolvedDate, ignored -> new ResolutionAccumulator()
                );
                resAcc.add(durationDays);
            } else {
                openCount++;
                if (row.statusCategory() == StatusCategory.IN_PROGRESS) {
                    inProgressCount++;
                }
                if (row.dueDate() != null && row.dueDate().isBefore(today)) {
                    overdueCount++;
                }
            }

            if (actorId.equals(row.assigneeId())) {
                assignedToMe.add(item);
                if (row.statusCategory() != StatusCategory.DONE) {
                    inProgressByMe.add(item);
                }
            }
            if (row.watching()) {
                watchedIssues.add(item);
            }

            String assigneeKey = row.assigneeId() != null ? "U:" + row.assigneeId() : "UNASSIGNED";
            AssigneeAccumulator asgAcc = assigneeBuckets.computeIfAbsent(assigneeKey, ignored ->
                    new AssigneeAccumulator(
                            row.assigneeId(),
                            row.assigneeName() != null ? row.assigneeName() : UNASSIGNED_LABEL,
                            row.assigneeAvatarColor() != null ? row.assigneeAvatarColor() : UNASSIGNED_COLOR
                    ));
            asgAcc.increment(row.statusCategory() == StatusCategory.DONE);

            String statusKey = row.statusCategory().name() + ":" + row.statusName();
            StatusAccumulator stAcc = statusBuckets.computeIfAbsent(statusKey, ignored ->
                    new StatusAccumulator(row.statusCategory(), row.statusName(), row.statusColor()));
            stAcc.count++;
        }

        List<AssigneeStatItem> assigneeStats = assigneeBuckets.values().stream()
                .map(acc -> new AssigneeStatItem(
                        acc.userId,
                        acc.displayName,
                        acc.avatarColor,
                        acc.count,
                        acc.openCount,
                        acc.doneCount,
                        calculatePercentage(acc.count, totalCount)
                ))
                .sorted(Comparator.comparingLong(AssigneeStatItem::count).reversed())
                .toList();

        List<StatusStatItem> statusStats = statusBuckets.values().stream()
                .map(acc -> new StatusStatItem(
                        acc.category,
                        acc.statusName,
                        acc.color,
                        acc.count,
                        calculatePercentage(acc.count, totalCount)
                ))
                .sorted(Comparator.comparingInt(item -> item.category().ordinal()))
                .toList();

        List<ResolutionTrendPoint> resolutionTrend = resolutionBuckets.entrySet().stream()
                .map(entry -> new ResolutionTrendPoint(
                        entry.getKey(),
                        entry.getValue().count,
                        Math.round((entry.getValue().totalDays / entry.getValue().count) * 10.0) / 10.0
                ))
                .toList();

        return new DashboardSummaryResponse(
                totalCount,
                openCount,
                inProgressCount,
                doneCount,
                overdueCount,
                assigneeStats,
                statusStats,
                resolutionTrend,
                assignedToMe,
                inProgressByMe,
                watchedIssues,
                allIssues
        );
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: WBS Gantt-Chart 렌더링을 위한 계층 부모 ID, 일정, 진행률 및 블로킹 의존성 목록을 배치 조회한다.
     */
    @Transactional(readOnly = true)
    public List<WbsGanttItemResponse> getWbsGanttItems(Long workspaceId, Long projectId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        if (projectId != null) {
            projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
        }

        List<DashboardIssueRow> rows = dashboardQueryMapper.selectWorkspaceDashboardIssues(
                workspaceId, projectId, actorId
        );
        if (rows.isEmpty()) {
            return List.of();
        }

        List<Long> issueIds = rows.stream().map(DashboardIssueRow::id).toList();
        List<BlockerEdgeRow> edges = dashboardQueryMapper.selectBlockingEdgesByIssueIds(issueIds);
        Map<Long, List<Long>> blockersByTarget = new HashMap<>();
        for (BlockerEdgeRow edge : edges) {
            blockersByTarget.computeIfAbsent(edge.targetIssueId(), ignored -> new ArrayList<>())
                    .add(edge.sourceIssueId());
        }

        return rows.stream()
                .sorted(Comparator.comparingLong(DashboardIssueRow::id))
                .map(row -> new WbsGanttItemResponse(
                        row.id(),
                        row.projectId(),
                        row.projectKey(),
                        row.projectName(),
                        row.issueKey(),
                        row.issueType(),
                        row.priority(),
                        row.statusId(),
                        row.statusName(),
                        row.statusCategory(),
                        row.statusColor(),
                        row.parentIssueId(),
                        row.title(),
                        row.reporterName(),
                        row.assigneeId(),
                        row.assigneeName(),
                        row.assigneeAvatarColor(),
                        row.startDate(),
                        row.dueDate(),
                        calculateProgressPercent(row),
                        row.subtaskTotal(),
                        row.subtaskDone(),
                        row.checklistTotal(),
                        row.checklistDone(),
                        row.openBlockerCount(),
                        List.copyOf(blockersByTarget.getOrDefault(row.id(), List.of())),
                        row.createdAt(),
                        row.updatedAt()
                ))
                .toList();
    }

    private DashboardIssueItem toIssueItem(DashboardIssueRow row) {
        return new DashboardIssueItem(
                row.id(),
                row.projectId(),
                row.projectKey(),
                row.projectName(),
                row.issueKey(),
                row.issueType(),
                row.priority(),
                row.statusId(),
                row.statusName(),
                row.statusCategory(),
                row.statusColor(),
                row.sprintName(),
                row.parentIssueId(),
                row.title(),
                row.reporterId(),
                row.reporterName(),
                row.assigneeId(),
                row.assigneeName(),
                row.assigneeAvatarColor(),
                row.startDate(),
                row.dueDate(),
                calculateProgressPercent(row),
                row.subtaskTotal(),
                row.subtaskDone(),
                row.checklistTotal(),
                row.checklistDone(),
                row.openBlockerCount(),
                row.commentCount(),
                row.watching(),
                row.createdAt(),
                row.updatedAt()
        );
    }

    private int calculateProgressPercent(DashboardIssueRow row) {
        if (row.statusCategory() == StatusCategory.DONE) {
            return 100;
        }
        if (row.subtaskTotal() > 0L) {
            return (int) Math.round((row.subtaskDone() * 100.0) / row.subtaskTotal());
        }
        if (row.checklistTotal() > 0L) {
            return (int) Math.round((row.checklistDone() * 100.0) / row.checklistTotal());
        }
        if (row.statusCategory() == StatusCategory.IN_PROGRESS) {
            return 50;
        }
        return 0;
    }

    private double calculatePercentage(long part, long total) {
        if (total <= 0L) {
            return 0.0;
        }
        return Math.round((part * 1000.0) / total) / 10.0;
    }

    private static final class AssigneeAccumulator {

        private final Long userId;
        private final String displayName;
        private final String avatarColor;
        private long count;
        private long openCount;
        private long doneCount;

        private AssigneeAccumulator(Long userId, String displayName, String avatarColor) {
            this.userId = userId;
            this.displayName = displayName;
            this.avatarColor = avatarColor;
        }

        private void increment(boolean done) {
            count++;
            if (done) {
                doneCount++;
            } else {
                openCount++;
            }
        }
    }

    private static final class StatusAccumulator {

        private final StatusCategory category;
        private final String statusName;
        private final String color;
        private long count;

        private StatusAccumulator(StatusCategory category, String statusName, String color) {
            this.category = category;
            this.statusName = statusName;
            this.color = color;
        }
    }

    private static final class ResolutionAccumulator {

        private long count;
        private double totalDays;

        private void add(double days) {
            count++;
            totalDays += days;
        }
    }
}
