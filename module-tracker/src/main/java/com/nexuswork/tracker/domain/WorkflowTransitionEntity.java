package com.nexuswork.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 워크플로우에서 허용되는 상태 간 전이 규칙(from -> to)을 정의한다.
 */
@Getter
@Entity
@Table(
        name = "tracker_workflow_transition",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_workflow_transition",
                columnNames = {"project_id", "from_status_id", "to_status_id"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkflowTransitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "from_status_id", nullable = false)
    private Long fromStatusId;

    @Column(name = "to_status_id", nullable = false)
    private Long toStatusId;

    @Builder
    private WorkflowTransitionEntity(Long projectId, Long fromStatusId, Long toStatusId) {
        this.projectId = projectId;
        this.fromStatusId = fromStatusId;
        this.toStatusId = toStatusId;
    }
}
