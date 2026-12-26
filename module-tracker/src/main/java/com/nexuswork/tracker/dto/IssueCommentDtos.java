package com.nexuswork.tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈 댓글·1단계 대댓글 스레드, 수정·소프트 삭제, 보고자 및 지켜보는 사람(Watcher) DTO 모음.
 */
public final class IssueCommentDtos {

    private IssueCommentDtos() {
    }

    public record CreateCommentRequest(
            @NotBlank(message = "댓글 내용은 필수입니다.")
            @Size(max = 5000)
            String body,

            Long parentCommentId,
            boolean shareToGithub,
            List<Long> mentionedUserIds
    ) {

        /**
         * Date: 2026-11-24
         * Author: Antigravity
         * Purpose: 기존 단순 본문 전달 호출부와의 하위 호환성을 유지하는 보조 생성자.
         */
        public CreateCommentRequest(String body) {
            this(body, null, false, List.of());
        }
    }

    public record UpdateCommentRequest(
            @NotBlank(message = "댓글 내용은 필수입니다.")
            @Size(max = 5000)
            String body
    ) {
    }

    public record IssueCommentRow(
            Long id,
            Long issueId,
            Long parentCommentId,
            Long authorId,
            String authorName,
            String authorAvatarColor,
            String body,
            boolean edited,
            boolean deleted,
            String externalSource,
            String externalAuthorName,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record IssueCommentResponse(
            Long id,
            Long issueId,
            Long parentCommentId,
            Long authorId,
            String authorName,
            String authorAvatarColor,
            String body,
            boolean edited,
            boolean deleted,
            String externalSource,
            String externalAuthorName,
            Instant createdAt,
            Instant updatedAt,
            List<IssueCommentResponse> replies
    ) {
    }

    public record UpdateReporterRequest(
            @NotNull(message = "새 보고자 ID는 필수입니다.")
            Long reporterId
    ) {
    }

    public record IssueWatcherResponse(
            Long userId,
            String displayName,
            String email,
            String avatarColor,
            Instant addedAt
    ) {
    }

    public record WatcherSummaryResponse(
            boolean watching,
            List<IssueWatcherResponse> watchers
    ) {
    }
}
