package com.nexuswork.linksearch.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.linksearch.domain.NotificationEntity;
import com.nexuswork.linksearch.dto.LinkSearchDtos.NotificationResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.NotificationSummaryResponse;
import com.nexuswork.linksearch.repository.NotificationRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 워크스페이스 사용자별 @멘션 및 지켜보는 사람(Watcher) 알림 생성·조회·읽음 처리를 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final String TYPE_COMMENT_MENTION = "COMMENT_MENTION";
    private static final String TYPE_WATCHER_COMMENT = "WATCHER_COMMENT";

    private final NotificationRepository notificationRepository;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 댓글 @멘션 대상과 워처 수신자 목록을 중복 없이 병합하여 영구 알림으로 일괄 저장한다.
     */
    @Transactional
    public void createCommentNotifications(
            IssueCommentCreatedEvent event,
            Set<Long> mentionedUserIds,
            Set<Long> watcherUserIds,
            String preview
    ) {
        Map<Long, String> recipientTypes = new LinkedHashMap<>();
        for (Long watcherId : watcherUserIds) {
            if (watcherId != null && !watcherId.equals(event.authorId())) {
                recipientTypes.put(watcherId, TYPE_WATCHER_COMMENT);
            }
        }
        // @mention takes priority over watcher notification if a user is both.
        for (Long mentionedId : mentionedUserIds) {
            if (mentionedId != null && !mentionedId.equals(event.authorId())) {
                recipientTypes.put(mentionedId, TYPE_COMMENT_MENTION);
            }
        }
        if (recipientTypes.isEmpty()) {
            return;
        }

        List<NotificationEntity> entities = new ArrayList<>(recipientTypes.size());
        String safePreview = preview == null ? "" : preview;
        String safeActorName = (event.authorName() == null || event.authorName().isBlank()) ? "멤버" : event.authorName();
        for (Map.Entry<Long, String> entry : recipientTypes.entrySet()) {
            String notificationType = entry.getValue();
            String prefix = TYPE_COMMENT_MENTION.equals(notificationType)
                    ? safeActorName + "님이 댓글에서 회원님을 멘션했습니다: "
                    : safeActorName + "님이 지켜보는 이슈에 댓글을 남겼습니다: ";
            String rawMsg = prefix + safePreview;
            String boundedMsg = rawMsg.length() > 295 ? rawMsg.substring(0, 292) + "..." : rawMsg;

            entities.add(NotificationEntity.builder()
                    .workspaceId(event.workspaceId())
                    .recipientUserId(entry.getKey())
                    .actorId(event.authorId())
                    .actorName(event.authorName())
                    .issueId(event.issueId())
                    .issueKey(event.issueKey())
                    .issueTitle(event.issueTitle())
                    .commentId(event.commentId())
                    .notificationType(notificationType)
                    .message(boundedMsg)
                    .build());
        }

        notificationRepository.saveAll(entities);
        log.info("Created comment notifications: workspaceId={}, issueKey={}, recipientCount={}",
                event.workspaceId(), event.issueKey(), entities.size());
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 현재 로그인 사용자의 최근 알림 목록과 미읽음 건수를 조회한다.
     */
    @Transactional(readOnly = true)
    public NotificationSummaryResponse listMyNotifications(Long workspaceId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);

        long unreadCount = notificationRepository.countByWorkspaceIdAndRecipientUserIdAndReadFalse(workspaceId, userId);
        List<NotificationResponse> notifications = notificationRepository
                .findTop40ByWorkspaceIdAndRecipientUserIdOrderByIdDesc(workspaceId, userId)
                .stream()
                .map(this::toResponse)
                .toList();
        return new NotificationSummaryResponse(unreadCount, notifications);
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 단일 알림을 읽음 상태로 변경한다.
     */
    @Transactional
    public NotificationResponse markAsRead(Long workspaceId, Long notificationId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);

        NotificationEntity entity = notificationRepository
                .findByIdAndWorkspaceIdAndRecipientUserId(notificationId, workspaceId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "알림을 찾을 수 없습니다."));
        entity.markAsRead();
        return toResponse(entity);
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 현재 워크스페이스 내 사용자의 모든 미읽음 알림을 일괄 읽음 처리한다.
     */
    @Transactional
    public void markAllAsRead(Long workspaceId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);
        notificationRepository.markAllRead(workspaceId, userId, Instant.now());
    }

    private NotificationResponse toResponse(NotificationEntity entity) {
        return new NotificationResponse(
                entity.getId(),
                entity.getWorkspaceId(),
                entity.getActorId(),
                entity.getActorName(),
                entity.getIssueId(),
                entity.getIssueKey(),
                entity.getIssueTitle(),
                entity.getCommentId(),
                entity.getNotificationType(),
                entity.getMessage(),
                entity.isRead(),
                entity.getCreatedAt()
        );
    }
}
