package com.nexuswork.wiki.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 임의 깊이의 페이지 계층 조회, 사이클 방지 및 상속 권한 검사를 O(1) 조인으로 수행하기 위한 클로저 테이블 엔티티.
 */
@Getter
@Entity
@Table(name = "wiki_page_closure")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PageClosureEntity {

    @EmbeddedId
    private PageClosureId id;

    @Column(nullable = false)
    private int depth;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 조상·자손 페이지 ID와 깊이 정보를 가진 클로저 행을 생성한다.
     */
    public PageClosureEntity(Long ancestorId, Long descendantId, int depth) {
        this.id = new PageClosureId(ancestorId, descendantId);
        this.depth = depth;
    }
}
