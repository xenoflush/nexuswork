package com.nexuswork.linksearch.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ActivityLogResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.AttachmentResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.BacklinkPageResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.CreateManualLinkRequest;
import com.nexuswork.linksearch.dto.LinkSearchDtos.DeriveIssueFromPageRequest;
import com.nexuswork.linksearch.dto.LinkSearchDtos.DeriveIssueFromPageResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.EditorPresenceResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ResolveIssueCardsRequest;
import com.nexuswork.linksearch.dto.LinkSearchDtos.UnifiedSearchResultResponse;
import com.nexuswork.linksearch.service.AttachmentService;
import com.nexuswork.linksearch.service.AttachmentService.LoadedAttachment;
import com.nexuswork.linksearch.service.EntityLinkService;
import com.nexuswork.linksearch.service.PresenceService;
import com.nexuswork.linksearch.service.UnifiedSearchService;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈-문서 양방향 링크, 통합 검색, 첨부파일, 활동 로그 및 실시간 편집 프레즌스 REST 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}")
@RequiredArgsConstructor
public class LinkSearchController {

    private final EntityLinkService entityLinkService;
    private final UnifiedSearchService unifiedSearchService;
    private final AttachmentService attachmentService;
    private final PresenceService presenceService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 위키 페이지 본문에서 작업 이슈를 파생 생성하고 양방향 링크를 연결한다.
     */
    @PostMapping("/pages/{pageId}/derive-issue")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<DeriveIssueFromPageResponse> deriveIssueFromPage(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId,
            @Valid @RequestBody DeriveIssueFromPageRequest request
    ) {
        return ApiResponse.ok(entityLinkService.deriveIssueFromPage(
                workspaceId, pageId, SecurityUtils.currentUser(), request
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 특정 이슈를 참조하는 위키 페이지 백링크 목록을 조회한다.
     */
    @GetMapping("/issues/{issueId}/backlinks")
    public ApiResponse<List<BacklinkPageResponse>> getIssueBacklinks(
            @PathVariable Long workspaceId,
            @PathVariable Long issueId
    ) {
        return ApiResponse.ok(entityLinkService.getIssueBacklinks(
                workspaceId, issueId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 위키 문서 내 임베드된 이슈 키 목록의 최신 상태 카드를 N+1 없이 일괄 조회한다.
     */
    @PostMapping("/links/issue-cards")
    public ApiResponse<List<IssueSummaryResponse>> resolveIssueCards(
            @PathVariable Long workspaceId,
            @Valid @RequestBody ResolveIssueCardsRequest request
    ) {
        return ApiResponse.ok(entityLinkService.resolveIssueCardsByKeys(
                workspaceId, request.issueKeys(), SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 엔티티 간 수동 양방향 링크를 등록한다.
     */
    @PostMapping("/links")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Void> createManualLink(
            @PathVariable Long workspaceId,
            @Valid @RequestBody CreateManualLinkRequest request
    ) {
        entityLinkService.createManualLink(workspaceId, SecurityUtils.currentUserId(), request);
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 내 이슈와 문서를 권한 필터링과 함께 통합 검색한다.
     */
    @GetMapping("/search")
    public ApiResponse<List<UnifiedSearchResultResponse>> search(
            @PathVariable Long workspaceId,
            @RequestParam("q") String keyword,
            @RequestParam(required = false) Integer limit
    ) {
        return ApiResponse.ok(unifiedSearchService.search(
                workspaceId, SecurityUtils.currentUserId(), keyword, limit
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 엔티티에 첨부파일을 업로드한다.
     */
    @PostMapping("/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AttachmentResponse> uploadAttachment(
            @PathVariable Long workspaceId,
            @RequestParam EntityType entityType,
            @RequestParam Long entityId,
            @RequestParam("file") MultipartFile file
    ) {
        AuthenticatedUser actor = SecurityUtils.currentUser();
        return ApiResponse.ok(attachmentService.upload(
                workspaceId, entityType, entityId, actor.userId(), actor.displayName(), file
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 또는 페이지의 첨부파일 목록을 조회한다.
     */
    @GetMapping("/attachments")
    public ApiResponse<List<AttachmentResponse>> listAttachments(
            @PathVariable Long workspaceId,
            @RequestParam EntityType entityType,
            @RequestParam Long entityId
    ) {
        return ApiResponse.ok(attachmentService.listByEntity(
                workspaceId, entityType, entityId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 첨부파일을 안전한 다운로드 보안 헤더와 함께 스트리밍한다.
     */
    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> downloadAttachment(
            @PathVariable Long workspaceId,
            @PathVariable Long attachmentId
    ) {
        LoadedAttachment loaded = attachmentService.loadForDownload(
                workspaceId, attachmentId, SecurityUtils.currentUserId()
        );
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(loaded.metadata().getOriginalFilename(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(loaded.resource());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 최근 활동 감사 로그 목록을 조회한다.
     */
    @GetMapping("/activities")
    public ApiResponse<List<ActivityLogResponse>> listActivities(
            @PathVariable Long workspaceId,
            @RequestParam(required = false) Integer limit
    ) {
        return ApiResponse.ok(entityLinkService.listRecentActivities(
                workspaceId, SecurityUtils.currentUserId(), limit
        ));
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 권한 검증 후 첨부파일 메타데이터와 저장소 물리 파일을 삭제한다.
     */
    @DeleteMapping("/attachments/{attachmentId}")
    public ApiResponse<Void> deleteAttachment(
            @PathVariable Long workspaceId,
            @PathVariable Long attachmentId
    ) {
        attachmentService.deleteAttachment(workspaceId, attachmentId, SecurityUtils.currentUserId());
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 편집 중 프레즌스 하트비트를 전송하고 활성 편집자 목록을 갱신받는다.
     */
    @PostMapping("/pages/{pageId}/presence/heartbeat")
    public ApiResponse<List<EditorPresenceResponse>> heartbeat(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        return ApiResponse.ok(presenceService.heartbeat(
                workspaceId, pageId, SecurityUtils.currentUser()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지의 현재 편집 중 사용자 목록을 조회한다.
     */
    @GetMapping("/pages/{pageId}/presence")
    public ApiResponse<List<EditorPresenceResponse>> getPresence(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        return ApiResponse.ok(presenceService.getActiveEditors(
                workspaceId, pageId, SecurityUtils.currentUserId()
        ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 편집 모드 종료 시 프레즌스를 제거한다.
     */
    @DeleteMapping("/pages/{pageId}/presence")
    public ApiResponse<Void> leavePresence(
            @PathVariable Long workspaceId,
            @PathVariable Long pageId
    ) {
        presenceService.leavePage(workspaceId, pageId, SecurityUtils.currentUserId());
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 실시간 활동·편집 프레즌스 SSE 스트림을 연결한다.
     */
    @GetMapping(value = "/events/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamWorkspaceEvents(@PathVariable Long workspaceId) {
        return presenceService.subscribe(workspaceId, SecurityUtils.currentUserId());
    }
}
