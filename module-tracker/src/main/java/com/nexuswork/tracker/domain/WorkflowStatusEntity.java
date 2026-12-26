package com.nexuswork.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 칸반 보드 컬럼 및 커스텀 워크플로우 상태를 정의하는 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_workflow_status")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkflowStatusEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false, length = 60)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusCategory category;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = 16)
    private String color;

    @Builder
    private WorkflowStatusEntity(Long projectId, String name, StatusCategory category, int sortOrder, String color) {
        this.projectId = projectId;
        this.name = name;
        this.category = category;
        this.sortOrder = sortOrder;
        this.color = color;
    }
}
