package com.nexuswork.workspace.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.workspace.dto.AddWorkspaceMemberRequest;
import com.nexuswork.workspace.dto.CreateWorkspaceRequest;
import com.nexuswork.workspace.dto.UpdateMemberRoleRequest;
import com.nexuswork.workspace.dto.WorkspaceMemberResponse;
import com.nexuswork.workspace.dto.WorkspaceSummaryResponse;
import com.nexuswork.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 생성·목록 조회 및 멤버 역할 관리를 위한 REST API 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces")
@RequiredArgsConstructor
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자가 소속된 워크스페이스 목록을 조회한다.
     */
    @GetMapping
    public ApiResponse<List<WorkspaceSummaryResponse>> listMyWorkspaces() {
        return ApiResponse.ok(workspaceService.getMyWorkspaces(SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 신규 워크스페이스를 생성한다.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WorkspaceSummaryResponse> createWorkspace(@Valid @RequestBody CreateWorkspaceRequest request) {
        return ApiResponse.ok(workspaceService.createWorkspace(SecurityUtils.currentUserId(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 특정 워크스페이스의 소속 멤버 목록을 조회한다.
     */
    @GetMapping("/{workspaceId}/members")
    public ApiResponse<List<WorkspaceMemberResponse>> listMembers(@PathVariable Long workspaceId) {
        return ApiResponse.ok(workspaceService.getMembers(workspaceId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스에 신규 멤버를 추가한다.
     */
    @PostMapping("/{workspaceId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WorkspaceMemberResponse> addMember(
            @PathVariable Long workspaceId,
            @Valid @RequestBody AddWorkspaceMemberRequest request
    ) {
        return ApiResponse.ok(workspaceService.addMember(workspaceId, SecurityUtils.currentUserId(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버의 권한 역할을 변경한다.
     */
    @PatchMapping("/{workspaceId}/members/{targetUserId}")
    public ApiResponse<WorkspaceMemberResponse> updateMemberRole(
            @PathVariable Long workspaceId,
            @PathVariable Long targetUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request
    ) {
        return ApiResponse.ok(workspaceService.updateMemberRole(
                workspaceId,
                SecurityUtils.currentUserId(),
                targetUserId,
                request.role()
        ));
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 워크스페이스에서 특정 멤버를 제거한다.
     */
    @DeleteMapping("/{workspaceId}/members/{targetUserId}")
    public ApiResponse<Void> removeMember(
            @PathVariable Long workspaceId,
            @PathVariable Long targetUserId
    ) {
        workspaceService.removeMember(workspaceId, SecurityUtils.currentUserId(), targetUserId);
        return ApiResponse.ok();
    }
}
