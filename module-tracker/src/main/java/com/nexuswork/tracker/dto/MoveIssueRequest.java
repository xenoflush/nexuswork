package com.nexuswork.tracker.dto;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 칸반 보드 또는 백로그에서 이슈 드래그 이동 시 상태·스프린트·인접 이슈 기준 위치를 전달하는 DTO.
 */
public record MoveIssueRequest(
        Long targetStatusId,
        Long targetSprintId,
        boolean updateSprint,
        Long prevIssueId,
        Long nextIssueId
) {
}
