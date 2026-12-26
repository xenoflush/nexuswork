package com.nexuswork.tracker.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.tracker.dto.CreateProjectRequest;
import com.nexuswork.tracker.dto.CreateWorkflowStatusRequest;
import com.nexuswork.tracker.dto.ProjectResponse;
import com.nexuswork.tracker.dto.ProjectResponse.WorkflowStatusResponse;
import com.nexuswork.tracker.service.ProjectService;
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
 * Purpose: 트래커 프로젝트 생성, 목록·상세 조회 및 워크플로우 상태 컬럼 추가를 위한 REST 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 내 프로젝트 및 상태 컬럼 목록을 조회한다.
     */
    @GetMapping
    public ApiResponse<List<ProjectResponse>> listProjects(@PathVariable Long workspaceId) {
        return ApiResponse.ok(projectService.listProjects(workspaceId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 신규 프로젝트를 생성한다.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProjectResponse> createProject(
            @PathVariable Long workspaceId,
            @Valid @RequestBody CreateProjectRequest request
    ) {
        return ApiResponse.ok(projectService.createProject(workspaceId, SecurityUtils.currentUserId(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 프로젝트의 상세 정보를 조회한다.
     */
    @GetMapping("/{projectId}")
    public ApiResponse<ProjectResponse> getProject(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId
    ) {
        return ApiResponse.ok(projectService.getProject(workspaceId, projectId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 칸반 보드에 커스텀 워크플로우 상태 컬럼을 추가한다.
     */
    @PostMapping("/{projectId}/statuses")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WorkflowStatusResponse> addWorkflowStatus(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @Valid @RequestBody CreateWorkflowStatusRequest request
    ) {
        return ApiResponse.ok(projectService.addWorkflowStatus(
                workspaceId, projectId, SecurityUtils.currentUserId(), request
        ));
    }
}
