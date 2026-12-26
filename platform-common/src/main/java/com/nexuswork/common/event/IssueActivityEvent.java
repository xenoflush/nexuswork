package com.nexuswork.common.event;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈 생성·상태전이·댓글 등 주요 활동 이력을 통합 감사 스트림에 기록하기 위한 도메인 이벤트.
 */
public record IssueActivityEvent(
        Long workspaceId,
        Long projectId,
        Long issueId,
        String issueKey,
        String issueTitle,
        String actionType,
        String detail,
        Long actorId,
        String actorName
) {
}
