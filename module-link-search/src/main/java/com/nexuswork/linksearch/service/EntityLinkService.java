package com.nexuswork.linksearch.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.IssueActivityEvent;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.event.PageDeletedEvent;
import com.nexuswork.common.event.PageSavedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.linksearch.domain.ActivityLogEntity;
import com.nexuswork.linksearch.domain.EntityLinkEntity;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.domain.LinkType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ActivityLogResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.BacklinkPageResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.CreateManualLinkRequest;
import com.nexuswork.linksearch.dto.LinkSearchDtos.DeriveIssueFromPageRequest;
import com.nexuswork.linksearch.dto.LinkSearchDtos.DeriveIssueFromPageResponse;
import com.nexuswork.linksearch.mapper.LinkSearchQueryMapper;
import com.nexuswork.linksearch.repository.ActivityLogRepository;
import com.nexuswork.linksearch.repository.EntityLinkRepository;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.IssueWatcherEntity;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.mapper.IssueQueryMapper;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.IssueWatcherRepository;
import com.nexuswork.tracker.service.IssueService;
import com.nexuswork.wiki.domain.PageEntity;
import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
import com.nexuswork.wiki.repository.PageRepository;
import com.nexuswork.wiki.service.PageService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지-작업 이슈 간 양방향 지식-작업 그래프 동기화, 백링크 조회, 파생 이슈 생성 및 활동 로그를 처리한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EntityLinkService {

    private final EntityLinkRepository linkRepository;
    private final ActivityLogRepository activityLogRepository;
    private final IssueRepository issueRepository;
    private final IssueWatcherRepository watcherRepository;
    private final PageRepository pageRepository;
    private final IssueQueryMapper issueQueryMapper;
    private final LinkSearchQueryMapper linkSearchQueryMapper;
    private final IssueService issueService;
    private final PageService pageService;
    private final AccessControlPort accessControlPort;
    private final PresenceService presenceService;
    private final NotificationService notificationService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 저장 트랜잭션 내에서 AST에 포함된 이슈·페이지 임베드 링크를 증분 동기화하고 활동 이력을 남긴다.
     */
    @EventListener
    @Transactional
    public void onPageSaved(PageSavedEvent event) {
        linkRepository.deleteBySourceAndLinkType(EntityType.PAGE, event.pageId(), LinkType.EMBED);

        List<EntityLinkEntity> newLinks = new ArrayList<>();
        if (!event.embeddedIssueKeys().isEmpty()) {
            List<IssueEntity> matchedIssues = issueRepository.findByWorkspaceIdAndIssueKeyIn(
                    event.workspaceId(), event.embeddedIssueKeys()
            );
            for (IssueEntity issue : matchedIssues) {
                newLinks.add(EntityLinkEntity.builder()
                        .workspaceId(event.workspaceId())
                        .sourceType(EntityType.PAGE)
                        .sourceId(event.pageId())
                        .targetType(EntityType.ISSUE)
                        .targetId(issue.getId())
                        .linkType(LinkType.EMBED)
                        .createdBy(event.actorId())
                        .build());
            }
        }

        if (!event.linkedPageIds().isEmpty()) {
            List<PageEntity> linkedPages = pageRepository.findByIdIn(event.linkedPageIds());
            for (PageEntity targetPage : linkedPages) {
                if (targetPage.getWorkspaceId().equals(event.workspaceId())
                        && !targetPage.isArchived()
                        && !targetPage.getId().equals(event.pageId())) {
                    newLinks.add(EntityLinkEntity.builder()
                            .workspaceId(event.workspaceId())
                            .sourceType(EntityType.PAGE)
                            .sourceId(event.pageId())
                            .targetType(EntityType.PAGE)
                            .targetId(targetPage.getId())
                            .linkType(LinkType.EMBED)
                            .createdBy(event.actorId())
                            .build());
                }
            }
        }

        if (!newLinks.isEmpty()) {
            linkRepository.saveAll(newLinks);
        }

        recordActivity(
                event.workspaceId(),
                event.actorId(),
                event.actorName(),
                EntityType.PAGE,
                event.pageId(),
                event.pageTitle(),
                event.created() ? "PAGE_CREATED" : "PAGE_UPDATED",
                event.created() ? "문서 생성" : "문서 수정"
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 삭제 시 고아 링크를 정리하고 활동 로그를 기록한다.
     */
    @EventListener
    @Transactional
    public void onPageDeleted(PageDeletedEvent event) {
        linkRepository.deleteAllTouchingEntity(EntityType.PAGE, event.pageId());
        recordActivity(
                event.workspaceId(),
                event.actorId(),
                event.actorName(),
                EntityType.PAGE,
                event.pageId(),
                event.pageTitle(),
                "PAGE_ARCHIVED",
                "문서 보관"
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 트래커 모듈의 이슈 활동 이벤트를 감사 로그와 실시간 스트림에 기록한다.
     */
    @EventListener
    @Transactional
    public void onIssueActivity(IssueActivityEvent event) {
        recordActivity(
                event.workspaceId(),
                event.actorId(),
                event.actorName(),
                EntityType.ISSUE,
                event.issueId(),
                event.issueKey() + " " + event.issueTitle(),
                event.actionType(),
                event.detail()
        );
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 이슈 댓글 작성 시 @멘션 대상과 지켜보는 사람(Watcher)에게 활동 이력 및 실시간 SSE 알림을 전송한다.
     */
    @EventListener
    @Transactional
    public void onIssueCommentCreated(IssueCommentCreatedEvent event) {
        Set<Long> mentionedIds = new LinkedHashSet<>();
        if (event.mentionedUserIds() != null) {
            for (Long targetUserId : event.mentionedUserIds()) {
                if (targetUserId != null
                        && !targetUserId.equals(event.authorId())
                        && accessControlPort.isWorkspaceMember(event.workspaceId(), targetUserId)) {
                    mentionedIds.add(targetUserId);
                }
            }
        }

        Set<Long> watcherIds = new LinkedHashSet<>();
        for (IssueWatcherEntity watcher : watcherRepository.findByIdIssueId(event.issueId())) {
            Long watcherUserId = watcher.getId().getUserId();
            if (!watcherUserId.equals(event.authorId())) {
                watcherIds.add(watcherUserId);
            }
        }

        String preview = summarizeCommentPreview(event.body());
        if (!mentionedIds.isEmpty()) {
            recordActivity(
                    event.workspaceId(),
                    event.authorId(),
                    event.authorName(),
                    EntityType.ISSUE,
                    event.issueId(),
                    event.issueKey() + " " + event.issueTitle(),
                    "COMMENT_MENTION",
                    "댓글에서 멤버 " + mentionedIds.size() + "명을 멘션했습니다: " + preview
            );
        }

        Set<Long> recipients = new LinkedHashSet<>(mentionedIds);
        recipients.addAll(watcherIds);
        if (recipients.isEmpty()) {
            return;
        }

        notificationService.createCommentNotifications(event, mentionedIds, watcherIds, preview);

        Map<String, Object> notificationPayload = Map.ofEntries(
                Map.entry("workspaceId", event.workspaceId()),
                Map.entry("issueId", event.issueId()),
                Map.entry("issueKey", event.issueKey()),
                Map.entry("issueTitle", event.issueTitle()),
                Map.entry("commentId", event.commentId()),
                Map.entry("actorId", event.authorId()),
                Map.entry("actorName", event.authorName()),
                Map.entry("mentionedUserIds", List.copyOf(mentionedIds)),
                Map.entry("watcherUserIds", List.copyOf(watcherIds)),
                Map.entry("recipientUserIds", List.copyOf(recipients)),
                Map.entry("preview", preview)
        );
        publishCommentNotificationAfterCommit(event.workspaceId(), notificationPayload);
    }

    private void publishCommentNotificationAfterCommit(Long workspaceId, Map<String, Object> payload) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            presenceService.publishCommentNotification(workspaceId, payload);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                presenceService.publishCommentNotification(workspaceId, payload);
            }
        });
    }

    private String summarizeCommentPreview(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String singleLine = body.replace('\r', ' ').replace('\n', ' ').trim();
        return singleLine.length() > 80 ? singleLine.substring(0, 77) + "..." : singleLine;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 위키 페이지 본문 선택 영역에서 작업 이슈를 생성하고 DERIVED_FROM 양방향 링크를 단일 트랜잭션으로 연결한다.
     */
    @Transactional
    public DeriveIssueFromPageResponse deriveIssueFromPage(
            Long workspaceId,
            Long pageId,
            AuthenticatedUser actor,
            DeriveIssueFromPageRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        PageEntity page = pageRepository.findByIdAndWorkspaceIdAndArchivedFalse(pageId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "원본 위키 페이지를 찾을 수 없습니다."));
        pageService.requirePagePermission(page.getId(), actor.userId(), PagePermissionType.VIEW);
        pageService.requirePagePermission(page.getId(), actor.userId(), PagePermissionType.EDIT);

        IssueSummaryResponse createdIssue = issueService.createIssue(
                workspaceId,
                request.projectId(),
                actor,
                new CreateIssueRequest(
                        request.title(),
                        request.descriptionText(),
                        request.issueType(),
                        request.priority(),
                        null,
                        request.sprintId(),
                        null,
                        request.assigneeId(),
                        null
                )
        );

        linkRepository.save(EntityLinkEntity.builder()
                .workspaceId(workspaceId)
                .sourceType(EntityType.PAGE)
                .sourceId(pageId)
                .targetType(EntityType.ISSUE)
                .targetId(createdIssue.id())
                .linkType(LinkType.DERIVED_FROM)
                .createdBy(actor.userId())
                .build());

        PageDetailResponse updatedPage = request.appendEmbedToPage()
                ? pageService.appendIssueEmbed(workspaceId, pageId, actor, createdIssue.issueKey(), createdIssue.title())
                : pageService.getPage(workspaceId, pageId, actor.userId());

        log.info("Derived tracker issue from wiki page: pageId={}, issueKey={}", pageId, createdIssue.issueKey());
        return new DeriveIssueFromPageResponse(createdIssue, updatedPage);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 두 엔티티(이슈-페이지, 이슈-이슈 등) 간 수동 양방향 링크를 생성한다.
     */
    @Transactional
    public void createManualLink(Long workspaceId, Long actorId, CreateManualLinkRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        validateEntityAccess(workspaceId, request.sourceType(), request.sourceId(), actorId, PagePermissionType.VIEW);
        validateEntityAccess(workspaceId, request.targetType(), request.targetId(), actorId, PagePermissionType.VIEW);

        LinkType type = request.linkType() != null ? request.linkType() : LinkType.RELATES_TO;
        boolean exists = linkRepository.existsBySourceTypeAndSourceIdAndTargetTypeAndTargetIdAndLinkType(
                request.sourceType(), request.sourceId(), request.targetType(), request.targetId(), type
        );
        if (exists) {
            return;
        }

        linkRepository.save(EntityLinkEntity.builder()
                .workspaceId(workspaceId)
                .sourceType(request.sourceType())
                .sourceId(request.sourceId())
                .targetType(request.targetType())
                .targetId(request.targetId())
                .linkType(type)
                .createdBy(actorId)
                .build());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 특정 작업 이슈를 임베드·참조하고 있는 위키 문서(ACL 필터 적용) 역방향 백링크 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<BacklinkPageResponse> getIssueBacklinks(Long workspaceId, Long issueId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        issueRepository.findById(issueId)
                .filter(i -> i.getWorkspaceId().equals(workspaceId) && !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        return linkSearchQueryMapper.selectBacklinkPagesForIssue(workspaceId, issueId, actorId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 위키 페이지 본문에 삽입된 다수의 작업 이슈 키에 대한 실시간 요약 카드 목록을 N+1 없이 일괄 조회한다.
     */
    @Transactional(readOnly = true)
    public List<IssueSummaryResponse> resolveIssueCardsByKeys(
            Long workspaceId,
            List<String> rawKeys,
            Long actorId
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        if (rawKeys == null || rawKeys.isEmpty()) {
            return List.of();
        }
        List<String> normalized = rawKeys.stream()
                .filter(k -> k != null && !k.isBlank())
                .map(k -> k.trim().toUpperCase(Locale.ROOT))
                .distinct()
                .limit(100)
                .toList();
        if (normalized.isEmpty()) {
            return List.of();
        }
        return issueQueryMapper.selectIssuesByKeysInWorkspace(workspaceId, normalized);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스의 최근 활동 감사 스트림을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<ActivityLogResponse> listRecentActivities(Long workspaceId, Long actorId, Integer limit) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        int safeLimit = (limit == null || limit <= 0) ? 30 : Math.min(limit, 100);
        return linkSearchQueryMapper.selectRecentActivities(workspaceId, actorId, safeLimit);
    }

    private void validateEntityAccess(
            Long workspaceId,
            EntityType entityType,
            Long entityId,
            Long userId,
            PagePermissionType pagePerm
    ) {
        if (entityType == EntityType.ISSUE) {
            issueRepository.findById(entityId)
                    .filter(i -> i.getWorkspaceId().equals(workspaceId) && !i.isArchived())
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));
            return;
        }
        PageEntity page = pageRepository.findByIdAndWorkspaceIdAndArchivedFalse(entityId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "페이지를 찾을 수 없습니다."));
        pageService.requirePagePermission(page.getId(), userId, pagePerm);
    }

    private void recordActivity(
            Long workspaceId,
            Long actorId,
            String actorName,
            EntityType entityType,
            Long entityId,
            String label,
            String actionType,
            String detail
    ) {
        ActivityLogEntity saved = activityLogRepository.save(ActivityLogEntity.builder()
                .workspaceId(workspaceId)
                .actorId(actorId)
                .actorName(actorName)
                .entityType(entityType)
                .entityId(entityId)
                .entityLabel(label)
                .actionType(actionType)
                .detail(detail)
                .build());

        ActivityLogResponse response = new ActivityLogResponse(
                saved.getId(),
                saved.getActorId(),
                saved.getActorName(),
                saved.getEntityType(),
                saved.getEntityId(),
                saved.getEntityLabel(),
                saved.getActionType(),
                saved.getDetail(),
                saved.getCreatedAt()
        );
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            presenceService.publishActivity(workspaceId, response);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                presenceService.publishActivity(workspaceId, response);
            }
        });
    }
}
