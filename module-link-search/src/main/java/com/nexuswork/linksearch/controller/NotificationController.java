package com.nexuswork.linksearch.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.linksearch.dto.LinkSearchDtos.NotificationResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.NotificationSummaryResponse;
import com.nexuswork.linksearch.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 워크스페이스 사용자별 @멘션 및 지켜보는 이슈 알림함 API를 제공하는 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 사용자의 최근 알림과 미읽음 건수를 조회한다.
     */
    @GetMapping
    public ApiResponse<NotificationSummaryResponse> listMyNotifications(@PathVariable Long workspaceId) {
        return ApiResponse.ok(notificationService.listMyNotifications(
                workspaceId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 특정 알림을 읽음 처리한다.
     */
    @PatchMapping("/{notificationId}/read")
    public ApiResponse<NotificationResponse> markAsRead(
            @PathVariable Long workspaceId,
            @PathVariable Long notificationId
    ) {
        return ApiResponse.ok(notificationService.markAsRead(
                workspaceId, notificationId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 현재 워크스페이스의 미읽음 알림을 모두 읽음 처리한다.
     */
    @PatchMapping("/read-all")
    public ApiResponse<Void> markAllAsRead(@PathVariable Long workspaceId) {
        notificationService.markAllAsRead(workspaceId, SecurityUtils.currentUserId());
        return ApiResponse.ok();
    }
}
