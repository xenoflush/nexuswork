package com.nexuswork.wiki.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.wiki.dto.PageDtos.CreatePageRequest;
import com.nexuswork.wiki.dto.PageDtos.MovePageRequest;
import com.nexuswork.wiki.dto.PageDtos.PageBreadcrumbResponse;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
import com.nexuswork.wiki.dto.PageDtos.PageDraftResponse;
import com.nexuswork.wiki.dto.PageDtos.PagePermissionResponse;
import com.nexuswork.wiki.dto.PageDtos.PageTreeItemResponse;
import com.nexuswork.wiki.dto.PageDtos.PageVersionResponse;
import com.nexuswork.wiki.dto.PageDtos.SaveDraftRequest;
import com.nexuswork.wiki.dto.PageDtos.UpdatePagePermissionsRequest;
import com.nexuswork.wiki.dto.PageDtos.UpdatePageRequest;
import com.nexuswork.wiki.service.PageService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 계층 트리, 상세 CRUD, 트리 이동, 버전 이력·복원, 임시저장 및 접근 제한 API 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}")
@RequiredArgsConstructor
public class PageController {

    private final PageService pageService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 권한이 허용된 스페이스 내 페이지 계층 트리를 조회한다.
     */
    @GetMapping("/spaces/{spaceId}/pages/tree")
    public ApiResponse<List<PageTreeItemResponse>> getVisibleTree(
            @PathVariable Long workspaceId,
            @PathVariable Long spaceId
    ) {
        return ApiResponse.ok(pageService.getVisibleTree(workspaceId, spaceId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 스페이스 내에 루트 또는 하위 위키 페이지를 생성한다.
     */
    @PostMapping("/spaces/{spaceId}/pages")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PageDetailResponse> createPage(
            @PathVariable Long workspaceId,
            @PathVariable Long spaceId,
            @Valid @RequestBody CreatePageRequest request
    ) {
        return ApiResponse.ok(pageService.createPage(workspaceId, spaceId, SecurityUtils.currentUser(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 위키 페이지 상세 내용을 조회한다.
     */
    @GetMapping("/pages/{pageId}")
    public ApiResponse<PageDetailResponse> getPage(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        return ApiResponse.ok(pageService.getPage(workspaceId, pageId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지의 루트부터 현재 위치까지의 브레드크럼 경로를 반환한다.
     */
    @GetMapping("/pages/{pageId}/breadcrumbs")
    public ApiResponse<List<PageBreadcrumbResponse>> getBreadcrumbs(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        return ApiResponse.ok(pageService.getBreadcrumbs(workspaceId, pageId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 낙관적 잠금을 검증하여 페이지 본문을 저장한다.
     */
    @PutMapping("/pages/{pageId}")
    public ApiResponse<PageDetailResponse> updatePage(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId,
            @Valid @RequestBody UpdatePageRequest request
    ) {
        return ApiResponse.ok(pageService.updatePage(workspaceId, pageId, SecurityUtils.currentUser(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 위키 페이지 및 하위 트리를 다른 부모 아래 또는 새로운 순서로 이동한다.
     */
    @PostMapping("/pages/{pageId}/move")
    public ApiResponse<PageDetailResponse> movePage(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId,
            @RequestBody MovePageRequest request
    ) {
        return ApiResponse.ok(pageService.movePage(workspaceId, pageId, SecurityUtils.currentUser(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지와 하위 트리를 보관(소프트 삭제)한다.
     */
    @DeleteMapping("/pages/{pageId}")
    public ApiResponse<Void> archivePage(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        pageService.archivePage(workspaceId, pageId, SecurityUtils.currentUser());
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지의 버전 히스토리 목록을 조회한다.
     */
    @GetMapping("/pages/{pageId}/versions")
    public ApiResponse<List<PageVersionResponse>> listVersions(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        return ApiResponse.ok(pageService.listVersions(workspaceId, pageId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 선택한 과거 버전을 새로운 최신 버전으로 복원한다.
     */
    @PostMapping("/pages/{pageId}/versions/{versionNo}/restore")
    public ApiResponse<PageDetailResponse> restoreVersion(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId,
            @PathVariable int versionNo
    ) {
        return ApiResponse.ok(pageService.restoreVersion(workspaceId, pageId, versionNo, SecurityUtils.currentUser()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 편집 중 자동 임시저장 초안을 저장한다.
     */
    @PutMapping("/pages/{pageId}/draft")
    public ApiResponse<PageDraftResponse> saveDraft(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId,
            @Valid @RequestBody SaveDraftRequest request
    ) {
        return ApiResponse.ok(pageService.saveDraft(workspaceId, pageId, SecurityUtils.currentUserId(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 사용자의 페이지 임시저장 초안을 조회한다.
     */
    @GetMapping("/pages/{pageId}/draft")
    public ApiResponse<PageDraftResponse> getMyDraft(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        return ApiResponse.ok(pageService.getMyDraft(workspaceId, pageId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 접근 제한 설정 목록을 조회한다.
     */
    @GetMapping("/pages/{pageId}/permissions")
    public ApiResponse<List<PagePermissionResponse>> listPermissions(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        return ApiResponse.ok(pageService.listPermissions(workspaceId, pageId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 조회·편집 접근 제한 사용자 목록을 갱신한다.
     */
    @PutMapping("/pages/{pageId}/permissions")
    public ApiResponse<List<PagePermissionResponse>> updatePermissions(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId,
            @Valid @RequestBody UpdatePagePermissionsRequest request
    ) {
        return ApiResponse.ok(pageService.updatePermissions(
                workspaceId, pageId, SecurityUtils.currentUserId(), request
        ));
    }
}
