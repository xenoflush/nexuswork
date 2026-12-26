package com.nexuswork.tracker.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.tracker.dto.IssueCommentDtos.WatcherSummaryResponse;
import com.nexuswork.tracker.service.IssueWatcherService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈 지켜보는 사람(Watcher) 조회, 구독 토글 및 멤버 추가·제거 API 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/projects/{projectId}/issues/{issueId}/watchers")
@RequiredArgsConstructor
public class IssueWatcherController {

    private final IssueWatcherService watcherService;

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 이슈 워처 목록과 현재 사용자의 지켜보기 여부를 조회한다.
     */
    @GetMapping
    public ApiResponse<WatcherSummaryResponse> listWatchers(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId
    ) {
        return ApiResponse.ok(watcherService.listWatchers(
                workspaceId, projectId, issueId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 현재 사용자의 이슈 지켜보기 상태를 토글한다.
     */
    @PostMapping("/toggle")
    public ApiResponse<WatcherSummaryResponse> toggleWatch(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId
    ) {
        return ApiResponse.ok(watcherService.toggleWatch(
                workspaceId, projectId, issueId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 특정 워크스페이스 멤버를 이슈 워처로 추가한다.
     */
    @PostMapping("/{targetUserId}")
    public ApiResponse<WatcherSummaryResponse> addWatcher(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long targetUserId
    ) {
        return ApiResponse.ok(watcherService.addWatcher(
                workspaceId, projectId, issueId, targetUserId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 특정 멤버를 이슈 워처 목록에서 제거한다.
     */
    @DeleteMapping("/{targetUserId}")
    public ApiResponse<WatcherSummaryResponse> removeWatcher(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long targetUserId
    ) {
        return ApiResponse.ok(watcherService.removeWatcher(
                workspaceId, projectId, issueId, targetUserId, SecurityUtils.currentUserId()
        ));
    }
}
