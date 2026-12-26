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
 * Purpose: 페이지 편집 도중 브라우저 종료나 버전 충돌로 인한 작업 유실을 방지하는 사용자별 자동 임시저장 초안 엔티티.
 */
@Getter
@Entity
@Table(
        name = "wiki_page_draft",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_wiki_page_draft_user",
                columnNames = {"page_id", "user_id"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PageDraftEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "page_id", nullable = false)
    private Long pageId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "content_json", nullable = false, columnDefinition = "TEXT")
    private String contentJson;

    @Builder
    private PageDraftEntity(Long pageId, Long userId, String title, String contentJson) {
        this.pageId = pageId;
        this.userId = userId;
        this.title = title;
        this.contentJson = contentJson;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자의 자동 임시저장 초안 내용을 최신 상태로 덮어쓴다.
     */
    public void updateDraft(String newTitle, String newContentJson) {
        title = newTitle;
        contentJson = newContentJson;
    }
}
