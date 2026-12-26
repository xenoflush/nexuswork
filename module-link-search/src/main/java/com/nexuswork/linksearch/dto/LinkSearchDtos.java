package com.nexuswork.linksearch.dto;

import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.domain.LinkType;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 통합 링크, 문서 기반 이슈 파생, 통합 검색, 첨부파일, 활동 로그 및 편집 프레즌스 DTO 모음.
 */
public final class LinkSearchDtos {

    private LinkSearchDtos() {
    }

    public record DeriveIssueFromPageRequest(
            @NotNull(message = "대상 프로젝트 ID는 필수입니다.")
            Long projectId,

            @NotBlank(message = "이슈 제목은 필수입니다.")
            @Size(max = 255)
            String title,

            String descriptionText,
            IssueType issueType,
            IssuePriority priority,
            Long sprintId,
            Long assigneeId,
            boolean appendEmbedToPage
    ) {
    }

    public record DeriveIssueFromPageResponse(
            IssueSummaryResponse issue,
            PageDetailResponse page
    ) {
    }

    public record BacklinkPageResponse(
            Long pageId,
            Long spaceId,
            String spaceKey,
            String spaceName,
            String pageTitle,
            LinkType linkType,
            Instant updatedAt
    ) {
    }

    public record CreateManualLinkRequest(
            @NotNull EntityType sourceType,
            @NotNull Long sourceId,
            @NotNull EntityType targetType,
            @NotNull Long targetId,
            LinkType linkType
    ) {
    }

    public record UnifiedSearchResultResponse(
            String resultType,
            Long id,
            Long containerId,
            String code,
            String title,
            String snippet,
            String statusLabel,
            Instant updatedAt
    ) {
    }

    public record AttachmentResponse(
            Long id,
            EntityType entityType,
            Long entityId,
            String originalFilename,
            String contentType,
            long fileSize,
            Long uploadedBy,
            String uploadedByName,
            Instant createdAt
    ) {
    }

    public record ActivityLogResponse(
            Long id,
            Long actorId,
            String actorName,
            EntityType entityType,
            Long entityId,
            String entityLabel,
            String actionType,
            String detail,
            Instant createdAt
    ) {
    }

    public record EditorPresenceResponse(
            Long pageId,
            Long userId,
            String displayName,
            Instant lastSeenAt
    ) {
    }

    public record ResolveIssueCardsRequest(
            @NotNull List<String> issueKeys
    ) {
    }

    public record NotificationResponse(
            Long id,
            Long workspaceId,
            Long actorId,
            String actorName,
            Long issueId,
            String issueKey,
            String issueTitle,
            Long commentId,
            String notificationType,
            String message,
            boolean read,
            Instant createdAt
    ) {
    }

    public record NotificationSummaryResponse(
            long unreadCount,
            List<NotificationResponse> notifications
    ) {
    }
}
