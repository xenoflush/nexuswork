package com.nexuswork.linksearch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 내 이슈·위키 주요 변경 사항을 불변 기록으로 남기는 통합 활동 감사 로그 엔티티.
 */
@Getter
@Entity
@Table(name = "audit_activity_log")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ActivityLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "actor_name", nullable = false, length = 80)
    private String actorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 16)
    private EntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "entity_label", nullable = false, length = 255)
    private String entityLabel;

    @Column(name = "action_type", nullable = false, length = 40)
    private String actionType;

    @Column(length = 500)
    private String detail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private ActivityLogEntity(
            Long workspaceId,
            Long actorId,
            String actorName,
            EntityType entityType,
            Long entityId,
            String entityLabel,
            String actionType,
            String detail
    ) {
        this.workspaceId = workspaceId;
        this.actorId = actorId;
        this.actorName = actorName;
        this.entityType = entityType;
        this.entityId = entityId;
        this.entityLabel = entityLabel;
        this.actionType = actionType;
        this.detail = detail;
        this.createdAt = Instant.now();
    }
}
