package com.nexuswork.tracker.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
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
 * Purpose: 워크스페이스 내에서 이슈와 스프린트를 묶는 트래커 프로젝트 엔티티.
 */
@Getter
@Entity
@Table(
        name = "tracker_project",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_tracker_project_key",
                columnNames = {"workspace_id", "project_key"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "project_key", nullable = false, length = 12)
    private String projectKey;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "lead_user_id", nullable = false)
    private Long leadUserId;

    @Builder
    private ProjectEntity(Long workspaceId, String projectKey, String name, String description, Long leadUserId) {
        this.workspaceId = workspaceId;
        this.projectKey = projectKey;
        this.name = name;
        this.description = description;
        this.leadUserId = leadUserId;
    }
}
