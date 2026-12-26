package com.nexuswork.common.event;

import java.util.Set;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈 댓글·대댓글 등록 시 @멘션·워처 알림 및 선택적 GitHub PR 코멘트 동기화를 트리거하기 위한 도메인 이벤트.
 */
public record IssueCommentCreatedEvent(
        Long workspaceId,
        Long projectId,
        Long issueId,
        String issueKey,
        String issueTitle,
        Long commentId,
        Long parentCommentId,
        Long authorId,
        String authorName,
        String body,
        boolean shareToGithub,
        Set<Long> mentionedUserIds
) {
}
