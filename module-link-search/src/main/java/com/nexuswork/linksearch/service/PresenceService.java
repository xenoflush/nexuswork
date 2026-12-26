package com.nexuswork.linksearch.service;

import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ActivityLogResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.EditorPresenceResponse;
import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.service.PageService;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 편집 중 사용자 프레즌스 하트비트 및 워크스페이스 실시간 SSE 알림 스트림을 관리한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PresenceService {

    private static final long PRESENCE_TTL_SECONDS = 45L;
    private static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;

    private final AccessControlPort accessControlPort;
    private final PageService pageService;

    private final ConcurrentHashMap<Long, ConcurrentHashMap<Long, EditorSession>> pageEditors = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, CopyOnWriteArrayList<SseEmitter>> workspaceEmitters = new ConcurrentHashMap<>();

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 편집 중인 사용자의 하트비트를 갱신하고 현재 활성 편집자 목록을 반환한다.
     */
    public List<EditorPresenceResponse> heartbeat(Long workspaceId, Long pageId, AuthenticatedUser actor) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.VIEWER);
        pageService.requirePagePermission(pageId, actor.userId(), PagePermissionType.VIEW);

        Instant now = Instant.now();
        ConcurrentHashMap<Long, EditorSession> editors = pageEditors.computeIfAbsent(
                pageId, ignored -> new ConcurrentHashMap<>()
        );
        editors.put(actor.userId(), new EditorSession(workspaceId, pageId, actor.userId(), actor.displayName(), now));

        List<EditorPresenceResponse> active = collectActiveEditors(pageId, now);
        broadcast(workspaceId, "presence", Map.of("pageId", pageId, "editors", active));
        return active;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자가 페이지 편집 모드를 종료할 때 프레즌스 세션을 즉시 제거한다.
     */
    public void leavePage(Long workspaceId, Long pageId, Long userId) {
        ConcurrentHashMap<Long, EditorSession> editors = pageEditors.get(pageId);
        if (editors != null) {
            editors.remove(userId);
            if (editors.isEmpty()) {
                pageEditors.remove(pageId);
            }
        }
        broadcast(workspaceId, "presence", Map.of("pageId", pageId, "editors", collectActiveEditors(pageId, Instant.now())));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 특정 페이지의 현재 유효 편집자 목록을 반환한다.
     */
    public List<EditorPresenceResponse> getActiveEditors(Long workspaceId, Long pageId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);
        pageService.requirePagePermission(pageId, userId, PagePermissionType.VIEW);
        return collectActiveEditors(pageId, Instant.now());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 실시간 알림·프레즌스 수신을 위한 SSE 구독 스트림을 등록한다.
     */
    public SseEmitter subscribe(Long workspaceId, Long userId) {
        accessControlPort.requireWorkspaceRole(workspaceId, userId, WorkspaceRole.VIEWER);

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        CopyOnWriteArrayList<SseEmitter> list = workspaceEmitters.computeIfAbsent(
                workspaceId, ignored -> new CopyOnWriteArrayList<>()
        );
        list.add(emitter);

        Runnable cleanup = () -> removeEmitter(workspaceId, emitter);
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
     * Purpose: 워크스페이스 내 실시간 활동 이벤트를 모든 구독 클라이언트로 브로드캐스트한다.
     */
    public void publishActivity(Long workspaceId, ActivityLogResponse activity) {
        broadcast(workspaceId, "activity", activity);
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 댓글 @멘션 및 지켜보는 사람(Watcher) 실시간 알림 이벤트를 워크스페이스 SSE 스트림으로 브로드캐스트한다.
     */
    public void publishCommentNotification(Long workspaceId, Map<String, Object> payload) {
        broadcast(workspaceId, "comment-notification", payload);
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

    private void broadcast(Long workspaceId, String eventName, Object payload) {
        CopyOnWriteArrayList<SseEmitter> emitters = workspaceEmitters.get(workspaceId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(payload));
            } catch (Exception ex) {
                removeEmitter(workspaceId, emitter);
            }
        }
    }

    private void removeEmitter(Long workspaceId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> emitters = workspaceEmitters.get(workspaceId);
        if (emitters != null) {
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                workspaceEmitters.remove(workspaceId, emitters);
            }
        }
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
