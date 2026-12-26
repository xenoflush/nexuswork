package com.nexuswork.common.event;

import java.util.Set;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 저장 시 AST에서 추출된 이슈·페이지·멘션 참조 동기화를 트리거하기 위한 도메인 이벤트.
 */
public record PageSavedEvent(
        Long workspaceId,
        Long spaceId,
        Long pageId,
        String pageTitle,
        Long actorId,
        String actorName,
        boolean created,
        Set<String> embeddedIssueKeys,
        Set<Long> linkedPageIds,
        Set<Long> mentionedUserIds
) {
}
