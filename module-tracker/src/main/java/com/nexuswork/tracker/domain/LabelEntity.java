package com.nexuswork.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Purpose: 프로젝트 내 태스크 분류 및 필터링을 위한 라벨(태그) 엔티티.
 */
@Getter
@Entity
@Table(
        name = "tracker_label",
        uniqueConstraints = @UniqueConstraint(name = "uk_tracker_label", columnNames = {"project_id", "name"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LabelEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false, length = 40)
    private String name;

    @Column(nullable = false, length = 16)
    private String color;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private LabelEntity(Long workspaceId, Long projectId, String name, String color) {
        this.workspaceId = workspaceId;
        this.projectId = projectId;
        this.name = name;
        this.color = color != null ? color : "#0EA5E9";
        this.createdAt = Instant.now();
    }
}
