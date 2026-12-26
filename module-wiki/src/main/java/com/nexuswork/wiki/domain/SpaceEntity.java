package com.nexuswork.wiki.domain;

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
 * Purpose: 지식 문서 계층 트리를 담는 최상위 공간(Space) 엔티티.
 */
@Getter
@Entity
@Table(
        name = "wiki_space",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_wiki_space_key",
                columnNames = {"workspace_id", "space_key"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SpaceEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "space_key", nullable = false, length = 16)
    private String spaceKey;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Builder
    private SpaceEntity(Long workspaceId, String spaceKey, String name, String description, Long ownerId) {
        this.workspaceId = workspaceId;
        this.spaceKey = spaceKey;
        this.name = name;
        this.description = description;
        this.ownerId = ownerId;
    }
}
