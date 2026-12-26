package com.nexuswork.wiki.domain;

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
 * Purpose: 위키 페이지 저장 시점의 불변 스냅샷을 보존해 버전 이력 조회 및 복원을 지원하는 엔티티.
 */
@Getter
@Entity
@Table(
        name = "wiki_page_version",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_wiki_page_version",
                columnNames = {"page_id", "version_no"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PageVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "page_id", nullable = false)
    private Long pageId;

    @Column(name = "version_no", nullable = false)
    private int versionNo;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "content_json", nullable = false, columnDefinition = "TEXT")
    private String contentJson;

    @Column(name = "change_summary", length = 255)
    private String changeSummary;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private PageVersionEntity(
            Long pageId,
            int versionNo,
            String title,
            String contentJson,
            String changeSummary,
            Long createdBy
    ) {
        this.pageId = pageId;
        this.versionNo = versionNo;
        this.title = title;
        this.contentJson = contentJson;
        this.changeSummary = changeSummary;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }
}
