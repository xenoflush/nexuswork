package com.nexuswork.github.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.github.dto.GithubDtos.BindRepoRequest;
import com.nexuswork.github.dto.GithubDtos.BranchLinkResponse;
import com.nexuswork.github.dto.GithubDtos.CreateIntegrationRequest;
import com.nexuswork.github.dto.GithubDtos.CreateIssueBranchRequest;
import com.nexuswork.github.dto.GithubDtos.GenerateReleaseNotesRequest;
import com.nexuswork.github.dto.GithubDtos.IntegrationResponse;
import com.nexuswork.github.dto.GithubDtos.IssueDevPanelResponse;
import com.nexuswork.github.dto.GithubDtos.RepoBindingResponse;
import com.nexuswork.github.dto.GithubDtos.SimulateWebhookRequest;
import com.nexuswork.github.dto.GithubDtos.WebhookProcessResult;
import com.nexuswork.github.service.GithubService;
import com.nexuswork.github.service.GithubWebhookService;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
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
 * Purpose: GitHub 연동 설정, 저장소 바인딩, 브랜치 생성, 개발 현황 조회, 로컬 시뮬레이션 및 릴리즈 노트 생성 API 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/github")
@RequiredArgsConstructor
public class GithubController {

    private final GithubService githubService;
    private final GithubWebhookService githubWebhookService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스의 마스킹된 GitHub 연동 자격 증명 목록을 조회한다.
     */
    @GetMapping("/integrations")
    public ApiResponse<List<IntegrationResponse>> listIntegrations(@PathVariable Long workspaceId) {
        return ApiResponse.ok(githubService.listIntegrations(workspaceId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 신규 GitHub PAT 및 Webhook Secret 연동을 암호화 등록한다.
     */
    @PostMapping("/integrations")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<IntegrationResponse> createIntegration(
            @PathVariable Long workspaceId,
            @Valid @RequestBody CreateIntegrationRequest request
    ) {
        return ApiResponse.ok(githubService.createIntegration(
                workspaceId, SecurityUtils.currentUserId(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트와 바인딩된 GitHub 저장소 목록을 조회한다.
     */
    @GetMapping("/bindings")
    public ApiResponse<List<RepoBindingResponse>> listBindings(@PathVariable Long workspaceId) {
        return ApiResponse.ok(githubService.listRepoBindings(workspaceId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 트래커 프로젝트와 GitHub 저장소를 바인딩한다.
     */
    @PostMapping("/bindings")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RepoBindingResponse> bindRepository(
            @PathVariable Long workspaceId,
            @Valid @RequestBody BindRepoRequest request
    ) {
        return ApiResponse.ok(githubService.bindRepository(workspaceId, SecurityUtils.currentUserId(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 특정 이슈에 연결된 GitHub 브랜치, PR, 커밋 현황을 조회한다.
     */
    @GetMapping("/issues/{issueId}/dev-panel")
    public ApiResponse<IssueDevPanelResponse> getIssueDevPanel(
            @PathVariable Long workspaceId,
            @PathVariable Long issueId
    ) {
        return ApiResponse.ok(githubService.getIssueDevPanel(workspaceId, issueId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 기반 GitHub 작업 브랜치를 생성·연결한다.
     */
    @PostMapping("/issues/{issueId}/branches")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BranchLinkResponse> createIssueBranch(
            @PathVariable Long workspaceId,
            @PathVariable Long issueId,
            @Valid @RequestBody CreateIssueBranchRequest request
    ) {
        return ApiResponse.ok(githubService.createIssueBranch(
                workspaceId, issueId, SecurityUtils.currentUserId(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 로컬 환경에서 실제 서명 검증과 자동 상태 전이를 테스트하기 위한 Webhook 시뮬레이터를 실행한다.
     */
    @PostMapping("/bindings/{bindingId}/simulate")
    public ApiResponse<WebhookProcessResult> simulateWebhook(
            @PathVariable Long workspaceId,
            @PathVariable Long bindingId,
            @Valid @RequestBody SimulateWebhookRequest request
    ) {
        return ApiResponse.ok(githubWebhookService.simulateWebhook(
                workspaceId, bindingId, SecurityUtils.currentUser(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 스프린트 이슈와 머지된 PR 이력을 바탕으로 지식 베이스 릴리즈 노트 페이지를 자동 생성한다.
     */
    @PostMapping("/release-notes")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PageDetailResponse> generateReleaseNotes(
            @PathVariable Long workspaceId,
            @Valid @RequestBody GenerateReleaseNotesRequest request
    ) {
        return ApiResponse.ok(githubService.generateSprintReleaseNotes(
                workspaceId, SecurityUtils.currentUser(), request
        ));
    }
}
