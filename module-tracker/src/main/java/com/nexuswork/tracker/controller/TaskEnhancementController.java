package com.nexuswork.tracker.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.ChecklistItemResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateChecklistItemRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateIssueRelationRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateLabelRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueRelationResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueTaskOverviewResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueTaskPanelResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.LabelResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.MyTaskItemResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.SetParentIssueRequest;
import com.nexuswork.tracker.service.TaskEnhancementService;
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
 * Purpose: 라벨, 인라인 체크리스트, 서브태스크 계층, 블로킹 의존성 및 내 작업(My Tasks) API를 제공하는 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}")
@RequiredArgsConstructor
public class TaskEnhancementController {

    private final TaskEnhancementService taskEnhancementService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 로그인 사용자에게 배정된 미완료 작업 목록을 마감일·지연 기준으로 조회한다.
     */
    @GetMapping("/my-tasks")
    public ApiResponse<List<MyTaskItemResponse>> getMyTasks(@PathVariable Long workspaceId) {
        return ApiResponse.ok(taskEnhancementService.getMyTasks(workspaceId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 보드·백로그 카드 렌더링을 위한 이슈별 일정·진행률·라벨·블로킹 요약을 배치 조회한다.
     */
    @GetMapping("/projects/{projectId}/task-overviews")
    public ApiResponse<List<IssueTaskOverviewResponse>> getProjectTaskOverviews(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId
    ) {
        return ApiResponse.ok(taskEnhancementService.getProjectTaskOverviews(
                workspaceId, projectId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 이슈의 태스크 상세 패널(라벨·체크리스트·하위 태스크·의존성)을 조회한다.
     */
    @GetMapping("/projects/{projectId}/issues/{issueId}/task-panel")
    public ApiResponse<IssueTaskPanelResponse> getIssueTaskPanel(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId
    ) {
        return ApiResponse.ok(taskEnhancementService.getIssueTaskPanel(
                workspaceId, projectId, issueId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 내 라벨 목록을 조회한다.
     */
    @GetMapping("/projects/{projectId}/labels")
    public ApiResponse<List<LabelResponse>> listLabels(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId
    ) {
        return ApiResponse.ok(taskEnhancementService.listProjectLabels(
                workspaceId, projectId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 내 신규 라벨을 생성한다.
     */
    @PostMapping("/projects/{projectId}/labels")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<LabelResponse> createLabel(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @Valid @RequestBody CreateLabelRequest request
    ) {
        return ApiResponse.ok(taskEnhancementService.createLabel(
                workspaceId, projectId, SecurityUtils.currentUserId(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈에 라벨을 부착한다.
     */
    @PostMapping("/projects/{projectId}/issues/{issueId}/labels/{labelId}")
    public ApiResponse<Void> attachLabel(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long labelId
    ) {
        taskEnhancementService.attachLabel(workspaceId, projectId, issueId, labelId, SecurityUtils.currentUserId());
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈에서 라벨을 제거한다.
     */
    @DeleteMapping("/projects/{projectId}/issues/{issueId}/labels/{labelId}")
    public ApiResponse<Void> detachLabel(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long labelId
    ) {
        taskEnhancementService.detachLabel(workspaceId, projectId, issueId, labelId, SecurityUtils.currentUserId());
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈에 체크리스트 항목을 추가한다.
     */
    @PostMapping("/projects/{projectId}/issues/{issueId}/checklists")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ChecklistItemResponse> addChecklistItem(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @Valid @RequestBody CreateChecklistItemRequest request
    ) {
        return ApiResponse.ok(taskEnhancementService.addChecklistItem(
                workspaceId, projectId, issueId, SecurityUtils.currentUserId(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 체크리스트 항목의 완료 상태를 토글한다.
     */
    @PatchMapping("/projects/{projectId}/issues/{issueId}/checklists/{itemId}/toggle")
    public ApiResponse<ChecklistItemResponse> toggleChecklistItem(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long itemId
    ) {
        return ApiResponse.ok(taskEnhancementService.toggleChecklistItem(
                workspaceId, projectId, issueId, itemId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 체크리스트 항목을 삭제한다.
     */
    @DeleteMapping("/projects/{projectId}/issues/{issueId}/checklists/{itemId}")
    public ApiResponse<Void> deleteChecklistItem(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long itemId
    ) {
        taskEnhancementService.deleteChecklistItem(
                workspaceId, projectId, issueId, itemId, SecurityUtils.currentUserId()
        );
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈의 상위 부모 이슈 연결을 설정 또는 해제한다.
     */
    @PatchMapping("/projects/{projectId}/issues/{issueId}/parent")
    public ApiResponse<Void> setIssueParent(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @RequestBody SetParentIssueRequest request
    ) {
        taskEnhancementService.setIssueParent(
                workspaceId, projectId, issueId, request.parentIssueId(), SecurityUtils.currentUserId()
        );
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 간 블로킹·연관·중복 의존 관계를 추가한다.
     */
    @PostMapping("/projects/{projectId}/issues/{issueId}/relations")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<List<IssueRelationResponse>> addIssueRelation(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @Valid @RequestBody CreateIssueRelationRequest request
    ) {
        return ApiResponse.ok(taskEnhancementService.addIssueRelation(
                workspaceId, projectId, issueId, SecurityUtils.currentUserId(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 간 의존 관계를 삭제한다.
     */
    @DeleteMapping("/projects/{projectId}/relations/{relationId}")
    public ApiResponse<Void> removeIssueRelation(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long relationId
    ) {
        taskEnhancementService.removeIssueRelation(workspaceId, projectId, relationId, SecurityUtils.currentUserId());
        return ApiResponse.ok();
    }
}
