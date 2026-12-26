package com.nexuswork.tracker.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.CreateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentResponse;
import com.nexuswork.tracker.dto.IssueCommentDtos.UpdateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.UpdateReporterRequest;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.dto.MoveIssueRequest;
import com.nexuswork.tracker.dto.UpdateIssueRequest;
import com.nexuswork.tracker.service.IssueService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 작업 이슈 CRUD, 칸반·백로그 드래그 이동, 댓글 관리를 위한 REST 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}")
@RequiredArgsConstructor
public class IssueController {

    private final IssueService issueService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 보드 또는 백로그 이슈 목록을 필터 조건과 함께 조회한다.
     */
    @GetMapping("/projects/{projectId}/issues")
    public ApiResponse<List<IssueSummaryResponse>> listIssues(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @RequestParam(required = false) Long sprintId,
            @RequestParam(defaultValue = "false") boolean backlogOnly,
            @RequestParam(required = false) Long statusId,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) Integer offset
    ) {
        return ApiResponse.ok(issueService.listIssues(
                workspaceId,
                projectId,
                SecurityUtils.currentUserId(),
                sprintId,
                backlogOnly,
                statusId,
                assigneeId,
                keyword,
                limit,
                offset
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 내 이슈 키(예: NEXUS-1)로 이슈 상세를 조회한다.
     */
    @GetMapping("/issues/by-key/{issueKey}")
    public ApiResponse<IssueSummaryResponse> getIssueByKey(
            @PathVariable Long workspaceId,
            @PathVariable String issueKey
    ) {
        return ApiResponse.ok(issueService.getIssueByKey(workspaceId, issueKey, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 내 신규 이슈를 생성한다.
     */
    @PostMapping("/projects/{projectId}/issues")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<IssueSummaryResponse> createIssue(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @Valid @RequestBody CreateIssueRequest request
    ) {
        return ApiResponse.ok(issueService.createIssue(
                workspaceId, projectId, SecurityUtils.currentUser(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 제목, 설명, 우선순위, 담당자 등을 수정한다.
     */
    @PatchMapping("/projects/{projectId}/issues/{issueId}")
    public ApiResponse<IssueSummaryResponse> updateIssue(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @Valid @RequestBody UpdateIssueRequest request
    ) {
        return ApiResponse.ok(issueService.updateIssue(
                workspaceId, projectId, issueId, SecurityUtils.currentUser(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 칸반 보드 또는 백로그 내 드래그 이동(상태 전이 + LexoRank 변경)을 처리한다.
     */
    @PostMapping("/projects/{projectId}/issues/{issueId}/move")
    public ApiResponse<IssueSummaryResponse> moveIssue(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @RequestBody MoveIssueRequest request
    ) {
        return ApiResponse.ok(issueService.moveIssue(
                workspaceId, projectId, issueId, SecurityUtils.currentUser(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈의 댓글 목록을 조회한다.
     */
    @GetMapping("/projects/{projectId}/issues/{issueId}/comments")
    public ApiResponse<List<IssueCommentResponse>> listComments(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId
    ) {
        return ApiResponse.ok(issueService.listComments(
                workspaceId, projectId, issueId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈에 새 댓글 또는 1단계 대댓글을 등록한다.
     */
    @PostMapping("/projects/{projectId}/issues/{issueId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<IssueCommentResponse> addComment(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @Valid @RequestBody CreateCommentRequest request
    ) {
        return ApiResponse.ok(issueService.addComment(
                workspaceId, projectId, issueId, SecurityUtils.currentUser(), request
        ));
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 작성자 본인 확인 후 이슈 댓글 또는 대댓글을 수정한다.
     */
    @PatchMapping("/projects/{projectId}/issues/{issueId}/comments/{commentId}")
    public ApiResponse<IssueCommentResponse> updateComment(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long commentId,
            @Valid @RequestBody UpdateCommentRequest request
    ) {
        return ApiResponse.ok(issueService.updateComment(
                workspaceId, projectId, issueId, commentId, SecurityUtils.currentUser(), request
        ));
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 댓글 또는 대댓글을 소프트 삭제 처리한다.
     */
    @DeleteMapping("/projects/{projectId}/issues/{issueId}/comments/{commentId}")
    public ApiResponse<Void> deleteComment(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @PathVariable Long commentId
    ) {
        issueService.deleteComment(workspaceId, projectId, issueId, commentId, SecurityUtils.currentUser());
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 이슈의 보고자(Reporter)를 변경한다.
     */
    @PatchMapping("/projects/{projectId}/issues/{issueId}/reporter")
    public ApiResponse<IssueSummaryResponse> updateReporter(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId,
            @Valid @RequestBody UpdateReporterRequest request
    ) {
        return ApiResponse.ok(issueService.updateReporter(
                workspaceId, projectId, issueId, SecurityUtils.currentUser(), request.reporterId()
        ));
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 보고자 본인 또는 ADMIN 권한 확인 후 이슈를 소프트 삭제(보관)한다.
     */
    @DeleteMapping("/projects/{projectId}/issues/{issueId}")
    public ApiResponse<Void> archiveIssue(
            @PathVariable Long workspaceId,
            @PathVariable Long projectId,
            @PathVariable Long issueId
    ) {
        issueService.archiveIssue(workspaceId, projectId, issueId, SecurityUtils.currentUser());
        return ApiResponse.ok();
    }
}
