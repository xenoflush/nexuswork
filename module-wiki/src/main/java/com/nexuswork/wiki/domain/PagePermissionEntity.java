package com.nexuswork.wiki.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Purpose: 특정 위키 페이지와 그 하위 트리에 상속되는 사용자별 조회·편집 제한 ACL 엔티티.
 */
@Getter
@Entity
@Table(
        name = "wiki_page_permission",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_wiki_page_perm",
                columnNames = {"page_id", "user_id", "permission_type"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PagePermissionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "page_id", nullable = false)
    private Long pageId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "permission_type", nullable = false, length = 16)
    private PagePermissionType permissionType;

    @Builder
    private PagePermissionEntity(Long pageId, Long userId, PagePermissionType permissionType) {
        this.pageId = pageId;
        this.userId = userId;
        this.permissionType = permissionType;
    }
}
