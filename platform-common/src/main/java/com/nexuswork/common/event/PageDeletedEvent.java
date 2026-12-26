package com.nexuswork.common.event;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 삭제 시 연관된 양방향 링크 및 고아 리소스를 정리하기 위한 도메인 이벤트.
 */
public record PageDeletedEvent(
        Long workspaceId,
        Long pageId,
        String pageTitle,
        Long actorId,
        String actorName
) {
}
