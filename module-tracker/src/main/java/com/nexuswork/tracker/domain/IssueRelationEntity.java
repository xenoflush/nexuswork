package com.nexuswork.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 내 이슈 간 블로킹·연관·중복 의존성 방향 그래프를 저장하는 엔티티.
 */
@Getter
@Entity
@Table(
        name = "tracker_issue_relation",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_issue_relation",
                columnNames = {"source_issue_id", "target_issue_id", "relation_type"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueRelationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "source_issue_id", nullable = false)
    private Long sourceIssueId;

    @Column(name = "target_issue_id", nullable = false)
    private Long targetIssueId;

    @Enumerated(EnumType.STRING)
    @Column(name = "relation_type", nullable = false, length = 24)
    private IssueRelationType relationType;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private IssueRelationEntity(
            Long workspaceId,
            Long projectId,
            Long sourceIssueId,
            Long targetIssueId,
            IssueRelationType relationType,
            Long createdBy
    ) {
        this.workspaceId = workspaceId;
        this.projectId = projectId;
        this.sourceIssueId = sourceIssueId;
        this.targetIssueId = targetIssueId;
        this.relationType = relationType;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }
}
