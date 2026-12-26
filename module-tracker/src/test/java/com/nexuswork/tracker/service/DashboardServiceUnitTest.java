package com.nexuswork.tracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.ProjectEntity;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.dto.DashboardDtos.BlockerEdgeRow;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardIssueRow;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardSummaryResponse;
import com.nexuswork.tracker.dto.DashboardDtos.WbsGanttItemResponse;
import com.nexuswork.tracker.mapper.DashboardQueryMapper;
import com.nexuswork.tracker.repository.ProjectRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 대시보드 차트 통계 집계(담당자 분포·해결 시간 추이·워처 필터) 및 WBS Gantt 진행률·블로커 매핑 로직을 단위 테스트한다.
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceUnitTest {

    @Mock
    private DashboardQueryMapper dashboardQueryMapper;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private AccessControlPort accessControlPort;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardService(dashboardQueryMapper, projectRepository, accessControlPort);
    }

    @Test
    void getDashboardSummary_aggregatesChartsAssignedAndWatchedIssues() {
        Instant now = Instant.now();
        Instant createdThreeDaysAgo = now.minus(72, ChronoUnit.HOURS);

        DashboardIssueRow doneByAlice = new DashboardIssueRow(
                1L, 1L, 100L, "NEXUS", "Nexus", "NEXUS-1", IssueType.TASK, IssuePriority.HIGH,
                4L, "완료", StatusCategory.DONE, "#059669", 1L, "S1", null, "완료 티켓",
                10L, "Alice", 10L, "Alice", "#2563EB",
                LocalDate.now().minusDays(4), LocalDate.now().minusDays(1), 3,
                0L, 0L, 0L, 0L, 0L, 1L, true, createdThreeDaysAgo, now
        );
        DashboardIssueRow inProgByAliceOverdue = new DashboardIssueRow(
                2L, 1L, 100L, "NEXUS", "Nexus", "NEXUS-2", IssueType.STORY, IssuePriority.MEDIUM,
                2L, "진행 중", StatusCategory.IN_PROGRESS, "#2563EB", 1L, "S1", null, "진행 지연 티켓",
                20L, "Bob", 10L, "Alice", "#2563EB",
                LocalDate.now().minusDays(5), LocalDate.now().minusDays(2), 5,
                2L, 1L, 0L, 0L, 1L, 0L, false, createdThreeDaysAgo, now
        );
        DashboardIssueRow unassignedTodo = new DashboardIssueRow(
                3L, 1L, 100L, "NEXUS", "Nexus", "NEXUS-3", IssueType.BUG, IssuePriority.LOW,
                1L, "할 일", StatusCategory.TODO, "#64748B", null, null, null, "미배정 티켓",
                10L, "Alice", null, null, null,
                null, null, 1,
                0L, 0L, 4L, 1L, 0L, 0L, true, now, now
        );

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.VIEWER)).thenReturn(WorkspaceRole.ADMIN);
        when(dashboardQueryMapper.selectWorkspaceDashboardIssues(1L, null, 10L))
                .thenReturn(List.of(doneByAlice, inProgByAliceOverdue, unassignedTodo));

        DashboardSummaryResponse summary = dashboardService.getDashboardSummary(1L, null, 10L);

        assertThat(summary.totalCount()).isEqualTo(3L);
        assertThat(summary.doneCount()).isEqualTo(1L);
        assertThat(summary.inProgressCount()).isEqualTo(1L);
        assertThat(summary.openCount()).isEqualTo(2L);
        assertThat(summary.overdueCount()).isEqualTo(1L);

        assertThat(summary.assigneeStats()).hasSize(2);
        assertThat(summary.assigneeStats().get(0).displayName()).isEqualTo("Alice");
        assertThat(summary.assigneeStats().get(0).count()).isEqualTo(2L);
        assertThat(summary.assigneeStats().get(1).displayName()).isEqualTo("미배정");

        assertThat(summary.resolutionTrend()).hasSize(1);
        assertThat(summary.resolutionTrend().get(0).resolvedCount()).isEqualTo(1L);
        assertThat(summary.resolutionTrend().get(0).avgResolutionDays()).isEqualTo(3.0);

        assertThat(summary.assignedToMe()).hasSize(2);
        assertThat(summary.inProgressByMe()).hasSize(1);
        assertThat(summary.watchedIssues()).extracting(item -> item.issueKey())
                .containsExactly("NEXUS-1", "NEXUS-3");
    }

    @Test
    void getDashboardSummary_rejectsForeignProjectId() {
        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.VIEWER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(999L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dashboardService.getDashboardSummary(1L, 999L, 10L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    void getWbsGanttItems_calculatesProgressAndAttachesBlockers() {
        Instant now = Instant.now();
        DashboardIssueRow storyWithChecklist = new DashboardIssueRow(
                10L, 1L, 100L, "NEXUS", "Nexus", "NEXUS-10", IssueType.STORY, IssuePriority.HIGH,
                2L, "진행 중", StatusCategory.IN_PROGRESS, "#2563EB", 1L, "S1", 1L, "체크리스트 기반",
                10L, "Alice", 20L, "Bob", "#059669",
                LocalDate.now(), LocalDate.now().plusDays(4), 3,
                0L, 0L, 4L, 3L, 1L, 0L, false, now, now
        );
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.VIEWER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(dashboardQueryMapper.selectWorkspaceDashboardIssues(1L, 100L, 10L))
                .thenReturn(List.of(storyWithChecklist));
        when(dashboardQueryMapper.selectBlockingEdgesByIssueIds(List.of(10L)))
                .thenReturn(List.of(new BlockerEdgeRow(5L, 10L)));

        List<WbsGanttItemResponse> items = dashboardService.getWbsGanttItems(1L, 100L, 10L);

        assertThat(items).hasSize(1);
        assertThat(items.get(0).progressPercent()).isEqualTo(75);
        assertThat(items.get(0).blockerIssueIds()).containsExactly(5L);
    }
}
