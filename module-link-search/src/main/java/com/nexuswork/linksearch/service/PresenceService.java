package com.nexuswork.linksearch.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ActivityLogResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.EditorPresenceResponse;
import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.repository.PageRepository;
import com.nexuswork.wiki.service.PageService;
import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 편집 중 사용자 프레즌스 하트비트 및 권한 필터링된 워크스페이스 실시간 SSE 알림 스트림을 관리한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PresenceService {

    private static final long PRESENCE_TTL_SECONDS = 45L;
    private static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;
    private static final int MAX_SSE_PER_USER = 5;

    private final AccessControlPort accessControlPort;
    private final PageRepository pageRepository;
    private final PageService pageService;

    private final ConcurrentHashMap<Long, ConcurrentHashMap<Long, EditorSession>> pageEditors = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, CopyOnWriteArrayList<Subscriber>> workspaceSubscribers = new ConcurrentHashMap<>();

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 편집 중인 사용자의 하트비트를 갱신하고 조회 권한이 있는 구독자에게만 활성 편집자 목록을 전파한다.
     */
    public List<EditorPresenceResponse> heartbeat(Long workspaceId, Long pageId, AuthenticatedUser actor) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.VIEWER);
        requireActivePageInWorkspace(workspaceId, pageId);
        pageService.requirePagePermission(pageId, actor.userId(), PagePermissionType.VIEW);

        Instant now = Instant.now();
        ConcurrentHashMap<Long, EditorSession> editors = pageEditors.computeIfAbsent(
                pageId, ignored -> new ConcurrentHashMap<>()
        );
        editors.put(actor.userId(), new EditorSession(workspaceId, pageId, actor.userId(), actor.displayName(), now));

        List<EditorPresenceResponse> active = collectActiveEditors(pageId, now);
        broadcastFiltered(
                workspaceId,
                "presence",
                Map.of("pageId", pageId, "editors", active),
                sub -> pageService.canAccessPage(pageId, sub.userId(), PagePermissionType.VIEW)
        );
        return active;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버십 및 페이지 소속을 검증한 뒤 편집 프레즌스 세션을 즉시 제거한다.
     */
    public void leavePage(Long workspaceId, Long pageId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);
        requireActivePageInWorkspace(workspaceId, pageId);
        pageService.requirePagePermission(pageId, userId, PagePermissionType.VIEW);

        ConcurrentHashMap<Long, EditorSession> editors = pageEditors.get(pageId);
        if (editors != null) {
            editors.remove(userId);
            if (editors.isEmpty()) {
                pageEditors.remove(pageId, editors);
            }
        }
        List<EditorPresenceResponse> active = collectActiveEditors(pageId, Instant.now());
        broadcastFiltered(
                workspaceId,
                "presence",
                Map.of("pageId", pageId, "editors", active),
                sub -> pageService.canAccessPage(pageId, sub.userId(), PagePermissionType.VIEW)
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 특정 페이지의 현재 유효 편집자 목록을 반환한다.
     */
    public List<EditorPresenceResponse> getActiveEditors(Long workspaceId, Long pageId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);
        requireActivePageInWorkspace(workspaceId, pageId);
        pageService.requirePagePermission(pageId, userId, PagePermissionType.VIEW);
        return collectActiveEditors(pageId, Instant.now());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자별 연결 상한(최대 5개)을 적용하여 워크스페이스 실시간 SSE 구독 스트림을 등록한다.
     */
    public SseEmitter subscribe(Long workspaceId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        Subscriber subscriber = new Subscriber(userId, emitter);
        CopyOnWriteArrayList<Subscriber> list = workspaceSubscribers.computeIfAbsent(
                workspaceId, ignored -> new CopyOnWriteArrayList<>()
        );
        evictExcessUserConnections(list, userId);
        list.add(subscriber);

        Runnable cleanup = () -> removeSubscriber(workspaceId, subscriber);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("workspaceId", workspaceId)));
        } catch (IOException ex) {
            cleanup.run();
        }
        return emitter;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 실시간 활동 이벤트를 전송하며 지식 문서(PAGE) 이벤트는 VIEW 권한 보유자에게만 전달한다.
     */
    public void publishActivity(Long workspaceId, ActivityLogResponse activity) {
        Predicate<Subscriber> filter = (activity.entityType() == EntityType.PAGE)
                ? sub -> pageService.canAccessPage(activity.entityId(), sub.userId(), PagePermissionType.VIEW)
                : sub -> true;
        broadcastFiltered(workspaceId, "activity", activity, filter);
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 페이로드 내 수신자 목록을 추출해 대상 사용자에게만 댓글 알림 SSE 이벤트를 전송한다.
     */
    public void publishCommentNotification(Long workspaceId, Map<String, Object> payload) {
        Set<Long> recipients = extractRecipientIds(payload);
        publishCommentNotification(workspaceId, recipients, payload);
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 명시적 수신자 집합에 속한 구독자에게만 @멘션 및 워처 SSE 알림 이벤트를 전송한다.
     */
    public void publishCommentNotification(Long workspaceId, Set<Long> recipientUserIds, Map<String, Object> payload) {
        if (recipientUserIds == null || recipientUserIds.isEmpty()) {
            return;
        }
        broadcastFiltered(
                workspaceId,
                "comment-notification",
                payload,
                sub -> recipientUserIds.contains(sub.userId())
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 주기적으로 만료된 편집 프레즌스 세션을 메모리에서 회수해 누수를 방지한다.
     */
    @Scheduled(fixedDelay = 30_000L)
    public void evictExpiredPresence() {
        Instant cutoff = Instant.now().minusSeconds(PRESENCE_TTL_SECONDS);
        pageEditors.forEach((pageId, editors) -> {
            editors.entrySet().removeIf(entry -> entry.getValue().lastSeenAt().isBefore(cutoff));
            if (editors.isEmpty()) {
                pageEditors.remove(pageId, editors);
            }
        });
    }

    private void requireActivePageInWorkspace(Long workspaceId, Long pageId) {
        pageRepository.findByIdAndWorkspaceIdAndArchivedFalse(pageId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "페이지를 찾을 수 없습니다."));
    }

    private void evictExcessUserConnections(CopyOnWriteArrayList<Subscriber> list, Long userId) {
        List<Subscriber> userSubs = list.stream()
                .filter(sub -> sub.userId().equals(userId))
                .toList();
        if (userSubs.size() >= MAX_SSE_PER_USER) {
            int removeCount = userSubs.size() - MAX_SSE_PER_USER + 1;
            for (int i = 0; i < removeCount; i++) {
                Subscriber oldest = userSubs.get(i);
                list.remove(oldest);
                oldest.emitter().complete();
            }
        }
    }

    private Set<Long> extractRecipientIds(Map<String, Object> payload) {
        Object raw = payload != null ? payload.get("recipientUserIds") : null;
        if (!(raw instanceof Collection<?> col)) {
            return Set.of();
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Object item : col) {
            if (item instanceof Number number) {
                ids.add(number.longValue());
            }
        }
        return Set.copyOf(ids);
    }

    private List<EditorPresenceResponse> collectActiveEditors(Long pageId, Instant now) {
        ConcurrentHashMap<Long, EditorSession> editors = pageEditors.get(pageId);
        if (editors == null || editors.isEmpty()) {
            return List.of();
        }
        Instant cutoff = now.minusSeconds(PRESENCE_TTL_SECONDS);
        editors.entrySet().removeIf(entry -> entry.getValue().lastSeenAt().isBefore(cutoff));
        return editors.values().stream()
                .map(s -> new EditorPresenceResponse(s.pageId(), s.userId(), s.displayName(), s.lastSeenAt()))
                .toList();
    }

    private void broadcastFiltered(
            Long workspaceId,
            String eventName,
            Object payload,
            Predicate<Subscriber> recipientFilter
    ) {
        CopyOnWriteArrayList<Subscriber> subscribers = workspaceSubscribers.get(workspaceId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }
        for (Subscriber subscriber : subscribers) {
            if (!recipientFilter.test(subscriber)) {
                continue;
            }
            try {
                subscriber.emitter().send(SseEmitter.event().name(eventName).data(payload));
            } catch (Exception ex) {
                removeSubscriber(workspaceId, subscriber);
            }
        }
    }

    private void removeSubscriber(Long workspaceId, Subscriber subscriber) {
        CopyOnWriteArrayList<Subscriber> subscribers = workspaceSubscribers.get(workspaceId);
        if (subscribers != null) {
            subscribers.remove(subscriber);
            if (subscribers.isEmpty()) {
                workspaceSubscribers.remove(workspaceId, subscribers);
            }
        }
    }

    private record Subscriber(Long userId, SseEmitter emitter) {
    }

    private record EditorSession(
            Long workspaceId,
            Long pageId,
            Long userId,
            String displayName,
            Instant lastSeenAt
    ) {
    }
}
