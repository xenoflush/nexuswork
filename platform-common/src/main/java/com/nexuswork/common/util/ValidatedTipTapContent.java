package com.nexuswork.common.util;

import java.util.Set;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: TipTap JSON AST 검증 결과와 색인용 평문 및 추출된 교차 참조 정보를 담는 불변 결과 객체.
 */
public record ValidatedTipTapContent(
        String normalizedJson,
        String plainText,
        Set<String> embeddedIssueKeys,
        Set<Long> linkedPageIds,
        Set<Long> mentionedUserIds
) {
}
