package com.nexuswork.tracker.domain;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈 간 의존·연관 관계 유형(BLOCKS, RELATES_TO, DUPLICATES)을 정의한다.
 */
public enum IssueRelationType {
    BLOCKS,
    RELATES_TO,
    DUPLICATES
}
