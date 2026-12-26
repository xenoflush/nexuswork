package com.nexuswork.tracker.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 작업 이슈의 상세 속성, 워크플로우 상태, LexoRank 정렬 키 및 낙관적 잠금 버전을 관리하는 핵심 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_issue")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "issue_key", nullable = false, unique = true, length = 32)
    private String issueKey;

    @Column(name = "issue_seq", nullable = false)
    private long issueSeq;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue_type", nullable = false, length = 20)
    private IssueType issueType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssuePriority priority;

    @Column(name = "status_id", nullable = false)
    private Long statusId;

    @Column(name = "sprint_id")
    private Long sprintId;

    @Column(name = "parent_issue_id")
    private Long parentIssueId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "description_text", columnDefinition = "TEXT")
    private String descriptionText;

    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;

    @Column(name = "assignee_id")
    private Long assigneeId;

    @Column(name = "story_points")
    private Integer storyPoints;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "rank_key", nullable = false, length = 128)
    private String rankKey;

    @Column(nullable = false)
    private boolean archived;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Version
    private long version;

    @Builder
    private IssueEntity(
            Long workspaceId,
            Long projectId,
            String issueKey,
            long issueSeq,
            IssueType issueType,
            IssuePriority priority,
            Long statusId,
            Long sprintId,
            Long parentIssueId,
            String title,
            String descriptionText,
            Long reporterId,
            Long assigneeId,
            Integer storyPoints,
            String rankKey
    ) {
        this.workspaceId = workspaceId;
        this.projectId = projectId;
        this.issueKey = issueKey;
        this.issueSeq = issueSeq;
        this.issueType = issueType;
        this.priority = priority;
        this.statusId = statusId;
        this.sprintId = sprintId;
        this.parentIssueId = parentIssueId;
        this.title = title;
        this.descriptionText = descriptionText;
        this.reporterId = reporterId;
        this.assigneeId = assigneeId;
        this.storyPoints = storyPoints;
        this.rankKey = rankKey;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 제목, 설명, 유형, 우선순위, 담당자, 스토리 포인트를 갱신한다.
     */
    public void updateDetails(
            String newTitle,
            String newDescriptionText,
            IssueType newType,
            IssuePriority newPriority,
            Long newAssigneeId,
            Integer newStoryPoints,
            Long newSprintId
    ) {
        if (newTitle != null && !newTitle.isBlank()) {
            title = newTitle.trim();
        }
        if (newDescriptionText != null) {
            descriptionText = newDescriptionText;
        }
        if (newType != null) {
            issueType = newType;
        }
        if (newPriority != null) {
            priority = newPriority;
        }
        assigneeId = newAssigneeId;
        storyPoints = newStoryPoints;
        sprintId = newSprintId;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 보드·백로그 이동 시 이슈의 워크플로우 상태, 스프린트 및 LexoRank 정렬 키를 갱신한다.
     */
    public void move(Long newStatusId, Long newSprintId, String newRankKey) {
        if (newStatusId != null) {
            statusId = newStatusId;
        }
        sprintId = newSprintId;
        if (newRankKey != null) {
            rankKey = newRankKey;
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 리밸런싱 또는 스프린트 변경 시 정렬 키만 재할당한다.
     */
    public void assignRankKey(String newRankKey) {
        rankKey = newRankKey;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈의 시작일 및 마감일을 갱신한다.
     */
    public void updateSchedule(LocalDate newStartDate, LocalDate newDueDate) {
        startDate = newStartDate;
        dueDate = newDueDate;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈의 상위 부모 이슈 연결을 변경한다.
     */
    public void changeParentIssueId(Long newParentIssueId) {
        parentIssueId = newParentIssueId;
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 이슈의 보고자(Reporter)를 변경한다.
     */
    public void changeReporter(Long newReporterId) {
        reporterId = newReporterId;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 스프린트 종료 시 미완료 이슈를 대상 스프린트 또는 백로그(null)로 이관한다.
     */
    public void reassignSprint(Long targetSprintId) {
        sprintId = targetSprintId;
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 이슈를 소프트 삭제(보관) 상태로 전환하고 보관 시각을 기록한다.
     */
    public void archive() {
        archived = true;
        archivedAt = Instant.now();
    }
}
