package com.nexuswork.tracker.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Purpose: 이슈 댓글 및 1단계 대댓글 스레드, 수정·소프트 삭제, 외부 GitHub 코멘트 동기화 메타데이터를 관리하는 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_issue_comment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueCommentEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "issue_id", nullable = false)
    private Long issueId;

    @Column(name = "parent_comment_id")
    private Long parentCommentId;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(nullable = false)
    private boolean edited;

    @Column(nullable = false)
    private boolean deleted;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "external_source", length = 24)
    private String externalSource;

    @Column(name = "external_comment_id")
    private Long externalCommentId;

    @Column(name = "external_author_name", length = 120)
    private String externalAuthorName;

    @Builder
    private IssueCommentEntity(
            Long issueId,
            Long parentCommentId,
            Long authorId,
            String body,
            String externalSource,
            Long externalCommentId,
            String externalAuthorName
    ) {
        this.issueId = issueId;
        this.parentCommentId = parentCommentId;
        this.authorId = authorId;
        this.body = body;
        this.edited = false;
        this.deleted = false;
        this.externalSource = externalSource;
        this.externalCommentId = externalCommentId;
        this.externalAuthorName = externalAuthorName;
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 댓글 본문을 수정하고 수정됨 플래그를 표시한다.
     */
    public void editBody(String newBody) {
        body = newBody;
        edited = true;
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 대댓글 스레드 맥락 보존을 위해 소프트 삭제 처리하고 본문을 마스킹한다.
     */
    public void softDelete() {
        deleted = true;
        deletedAt = Instant.now();
        body = "삭제된 댓글입니다.";
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 외부 시스템(GitHub PR) 코멘트와 매핑해 웹훅 에코 중복을 차단한다.
     */
    public void linkExternal(String source, Long commentId) {
        externalSource = source;
        externalCommentId = commentId;
    }
}
