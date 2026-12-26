package com.nexuswork.tracker.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.tracker.dto.CreateSprintRequest;
import com.nexuswork.tracker.dto.SprintLifecycleRequest;
import com.nexuswork.tracker.dto.SprintResponse;
import com.nexuswork.tracker.service.SprintService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 스프린트 생성, 시작 및 종료(미완료 이슈 이관) REST 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/projects/{projectId}/sprints")
@RequiredArgsConstructor
public class SprintController {

    private final SprintService sprintService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트의 전체 스프린트 목록을 조회한다.
     */
    @GetMapping
    public ApiResponse<List<SprintResponse>> listSprints(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId
    ) {
        return ApiResponse.ok(sprintService.listSprints(workspaceId, projectId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 계획 상태의 신규 스프린트를 생성한다.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SprintResponse> createSprint(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @Valid @RequestBody CreateSprintRequest request
    ) {
        return ApiResponse.ok(sprintService.createSprint(
                workspaceId, projectId, SecurityUtils.currentUserId(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 스프린트를 ACTIVE 상태로 시작한다.
     */
    @PostMapping("/{sprintId}/start")
    public ApiResponse<SprintResponse> startSprint(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long sprintId,
            @RequestBody(required = false) SprintLifecycleRequest request
    ) {
        return ApiResponse.ok(sprintService.startSprint(
                workspaceId, projectId, sprintId, SecurityUtils.currentUserId(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 활성 스프린트를 종료하고 미완료 이슈를 지정 대상 또는 백로그로 이동한다.
     */
    @PostMapping("/{sprintId}/close")
    public ApiResponse<SprintResponse> closeSprint(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long sprintId,
            @RequestBody(required = false) SprintLifecycleRequest request
    ) {
        return ApiResponse.ok(sprintService.closeSprint(
                workspaceId, projectId, sprintId, SecurityUtils.currentUserId(), request
        ));
    }
}
