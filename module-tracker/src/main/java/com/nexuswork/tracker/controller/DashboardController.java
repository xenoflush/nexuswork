package com.nexuswork.tracker.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardSummaryResponse;
import com.nexuswork.tracker.dto.DashboardDtos.WbsGanttItemResponse;
import com.nexuswork.tracker.service.DashboardService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 작업 대시보드 차트·필터 통계 및 WBS Gantt-Chart 데이터 조회 REST API 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 대시보드 차트(담당자·상태·해결 추이) 및 나에게 할당/작업중/지켜보는 이슈 목록을 반환한다.
     */
    @GetMapping("/dashboard")
    public ApiResponse<DashboardSummaryResponse> getDashboard(
            @PathVariable Long workspaceId,
            @RequestParam(required = false) Long projectId
    ) {
        return ApiResponse.ok(dashboardService.getDashboardSummary(
                workspaceId, projectId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: WBS Gantt-Chart 계층 트리 및 일정·진행률·의존성 데이터를 반환한다.
     */
    @GetMapping("/wbs-gantt")
    public ApiResponse<List<WbsGanttItemResponse>> getWbsGantt(
            @PathVariable Long workspaceId,
            @RequestParam(required = false) Long projectId
    ) {
        return ApiResponse.ok(dashboardService.getWbsGanttItems(
                workspaceId, projectId, SecurityUtils.currentUserId()
        ));
    }
}
