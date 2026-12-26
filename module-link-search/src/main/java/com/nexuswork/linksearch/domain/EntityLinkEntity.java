package com.nexuswork.linksearch.domain;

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
 * Purpose: 문서와 이슈, 문서와 문서 간 양방향 참조 그래프를 저장하는 엔티티.
 */
@Getter
@Entity
@Table(
        name = "entity_link",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_entity_link",
                columnNames = {"source_type", "source_id", "target_type", "target_id", "link_type"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EntityLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 16)
    private EntityType sourceType;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 16)
    private EntityType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "link_type", nullable = false, length = 24)
    private LinkType linkType;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private EntityLinkEntity(
            Long workspaceId,
            EntityType sourceType,
            Long sourceId,
            EntityType targetType,
            Long targetId,
            LinkType linkType,
            Long createdBy
    ) {
        this.workspaceId = workspaceId;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.linkType = linkType;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }
}
