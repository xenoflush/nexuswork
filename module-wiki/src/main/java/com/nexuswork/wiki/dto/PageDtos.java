package com.nexuswork.wiki.dto;

import com.nexuswork.wiki.domain.PagePermissionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 CRUD, 계층 이동, 버전 관리 및 페이지 권한 설정용 요청·응답 DTO 모음.
 */
public final class PageDtos {

    private PageDtos() {
    }

    public record CreatePageRequest(
            Long parentId,

            @NotBlank(message = "페이지 제목은 필수입니다.")
            @Size(min = 1, max = 255)
            String title,

            String contentJson
    ) {
    }

    public record UpdatePageRequest(
            @NotBlank(message = "페이지 제목은 필수입니다.")
            @Size(min = 1, max = 255)
            String title,

            @NotBlank(message = "본문 JSON은 필수입니다.")
            String contentJson,

            @NotNull(message = "낙관적 잠금 검증을 위한 expectedVersion은 필수입니다.")
            Integer expectedVersion,

            @Size(max = 255)
            String changeSummary
    ) {
    }

    public record MovePageRequest(
            Long targetParentId,
            Long prevSiblingId,
            Long nextSiblingId
    ) {
    }

    public record SaveDraftRequest(
            @NotBlank
            @Size(max = 255)
            String title,

            @NotBlank
            String contentJson
    ) {
    }

    public record UpdatePagePermissionsRequest(
            @NotNull
            PagePermissionType permissionType,

            @NotNull
            List<Long> allowedUserIds
    ) {
    }

    public record PageTreeItemResponse(
            Long id,
            Long parentId,
            String title,
            String rankKey,
            int versionNo,
            boolean restricted,
            Instant updatedAt
    ) {
    }

    public record PageBreadcrumbResponse(
            Long id,
            String title,
            int depth
    ) {
    }

    public record PageDetailResponse(
            Long id,
            Long workspaceId,
            Long spaceId,
            Long parentId,
            String title,
            String contentJson,
            String plainText,
            String rankKey,
            int versionNo,
            Long createdBy,
            String createdByName,
            Long updatedBy,
            String updatedByName,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record PageVersionResponse(
            Long id,
            Long pageId,
            int versionNo,
            String title,
            String contentJson,
            String changeSummary,
            Long createdBy,
            String createdByName,
            Instant createdAt
    ) {
    }

    public record PageDraftResponse(
            Long pageId,
            String title,
            String contentJson,
            Instant updatedAt
    ) {
    }

    public record PagePermissionResponse(
            Long id,
            Long pageId,
            Long userId,
            String displayName,
            String email,
            PagePermissionType permissionType
    ) {
    }
}
