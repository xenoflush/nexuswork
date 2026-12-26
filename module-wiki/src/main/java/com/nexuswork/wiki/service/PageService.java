package com.nexuswork.wiki.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.PageDeletedEvent;
import com.nexuswork.common.event.PageSavedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.common.util.LexoRankCalculator;
import com.nexuswork.common.util.TipTapAstValidator;
import com.nexuswork.common.util.ValidatedTipTapContent;
import com.nexuswork.wiki.domain.PageClosureEntity;
import com.nexuswork.wiki.domain.PageDraftEntity;
import com.nexuswork.wiki.domain.PageEntity;
import com.nexuswork.wiki.domain.PagePermissionEntity;
import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.domain.PageVersionEntity;
import com.nexuswork.wiki.domain.SpaceEntity;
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
import com.nexuswork.wiki.mapper.PageQueryMapper;
import com.nexuswork.wiki.repository.PageClosureRepository;
import com.nexuswork.wiki.repository.PageDraftRepository;
import com.nexuswork.wiki.repository.PagePermissionRepository;
import com.nexuswork.wiki.repository.PageRepository;
import com.nexuswork.wiki.repository.PageVersionRepository;
import com.nexuswork.wiki.repository.SpaceRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 계층 생성·이동(Closure Table), 낙관적 잠금 저장, 버전 복원, 임시저장 및 상속 ACL 검증을 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PageService {

    private final SpaceRepository spaceRepository;
    private final PageRepository pageRepository;
    private final PageClosureRepository closureRepository;
    private final PageVersionRepository versionRepository;
    private final PageDraftRepository draftRepository;
    private final PagePermissionRepository permissionRepository;
    private final PageQueryMapper pageQueryMapper;
    private final AccessControlPort accessControlPort;
    private final TipTapAstValidator astValidator;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자가 조회 가능한 스페이스 내 페이지 트리를 단일 ACL 필터 쿼리로 반환한다.
     */
    @Transactional(readOnly = true)
    public List<PageTreeItemResponse> getVisibleTree(Long workspaceId, Long spaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireSpaceInWorkspace(workspaceId, spaceId);
        return pageQueryMapper.selectVisibleTreeBySpaceId(spaceId, actorId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 새 페이지를 생성하고 TipTap AST 보안 검증, Closure 행 구성 및 초기 버전 v1 스냅샷을 저장한다.
     */
    @Transactional
    public PageDetailResponse createPage(
            Long workspaceId,
            Long spaceId,
            AuthenticatedUser actor,
            CreatePageRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireSpaceInWorkspace(workspaceId, spaceId);

        Long parentId = request.parentId();
        if (parentId != null) {
            requireActivePageInSpace(spaceId, parentId);
            requirePagePermission(parentId, actor.userId(), PagePermissionType.VIEW);
            requirePagePermission(parentId, actor.userId(), PagePermissionType.EDIT);
        }

        ValidatedTipTapContent validated = astValidator.validateAndExtract(request.contentJson());
        String maxRank = pageRepository.findMaxSiblingRankKey(spaceId, parentId).orElse(null);
        String rankKey = (maxRank == null) ? LexoRankCalculator.initialRank() : LexoRankCalculator.between(maxRank, null);

        PageEntity page = PageEntity.builder()
                .workspaceId(workspaceId)
                .spaceId(spaceId)
                .parentId(parentId)
                .title(request.title().trim())
                .contentJson(validated.normalizedJson())
                .plainText(validated.plainText())
                .rankKey(rankKey)
                .versionNo(1)
                .createdBy(actor.userId())
                .updatedBy(actor.userId())
                .archived(false)
                .build();

        PageEntity saved = pageRepository.saveAndFlush(page);
        insertClosureRowsForNewPage(saved.getId(), parentId);
        if (LexoRankCalculator.needsRebalance(rankKey)) {
            rebalanceSiblings(spaceId, parentId);
        }

        saveVersionSnapshot(saved, "최초 생성", actor.userId());
        publishSavedEvent(saved, actor, true, validated);

        log.info("Wiki page created: spaceId={}, pageId={}, parentId={}", spaceId, saved.getId(), parentId);
        return pageQueryMapper.selectPageDetail(saved.getId());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 조상 상속 VIEW 권한을 검증한 뒤 페이지 상세 정보를 반환한다.
     */
    @Transactional(readOnly = true)
    public PageDetailResponse getPage(Long workspaceId, Long pageId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        PageEntity page = requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(page.getId(), actorId, PagePermissionType.VIEW);
        return pageQueryMapper.selectPageDetail(page.getId());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지의 루트부터 현재 페이지까지의 브레드크럼 경로를 조회한다.
     */
    @Transactional(readOnly = true)
    public List<PageBreadcrumbResponse> getBreadcrumbs(Long workspaceId, Long pageId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        PageEntity page = requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(page.getId(), actorId, PagePermissionType.VIEW);
        return pageQueryMapper.selectBreadcrumbs(page.getId());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 낙관적 잠금(expectedVersion) 및 편집 권한을 검증하고 페이지를 저장하며 새 버전 스냅샷을 남긴다.
     */
    @Transactional
    public PageDetailResponse updatePage(
            Long workspaceId,
            Long pageId,
            AuthenticatedUser actor,
            UpdatePageRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        PageEntity page = requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.VIEW);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.EDIT);

        if (!request.expectedVersion().equals(page.getVersionNo())) {
            throw new BusinessException(
                    ErrorCode.VERSION_CONFLICT,
                    ErrorCode.VERSION_CONFLICT.getDefaultMessage(),
                    Map.of(
                            "latestVersion", page.getVersionNo(),
                            "latestTitle", page.getTitle(),
                            "latestContentJson", page.getContentJson()
                    )
            );
        }

        ValidatedTipTapContent validated = astValidator.validateAndExtract(request.contentJson());
        page.updateContent(
                request.title().trim(),
                validated.normalizedJson(),
                validated.plainText(),
                actor.userId()
        );
        pageRepository.flush();

        saveVersionSnapshot(page, request.changeSummary(), actor.userId());
        draftRepository.deleteByPageIdAndUserId(pageId, actor.userId());
        publishSavedEvent(page, actor, false, validated);

        log.info("Wiki page updated: pageId={}, versionNo={}", pageId, page.getVersionNo());
        return pageQueryMapper.selectPageDetail(pageId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 문서 내 텍스트 선택으로 생성된 작업 이슈 임베드 노드를 현재 최신 버전 본문에 원자적으로 추가한다.
     */
    @Transactional
    public PageDetailResponse appendIssueEmbed(
            Long workspaceId,
            Long pageId,
            AuthenticatedUser actor,
            String issueKey,
            String issueTitle
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        PageEntity page = requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.VIEW);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.EDIT);

        String updatedJson = astValidator.appendIssueEmbed(page.getContentJson(), issueKey, issueTitle);
        ValidatedTipTapContent validated = astValidator.validateAndExtract(updatedJson);
        page.updateContent(page.getTitle(), validated.normalizedJson(), validated.plainText(), actor.userId());
        pageRepository.flush();

        saveVersionSnapshot(page, "이슈 연결 추가 (" + issueKey + ")", actor.userId());
        publishSavedEvent(page, actor, false, validated);
        return pageQueryMapper.selectPageDetail(pageId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사이클을 O(1)로 사전 차단하고 서브트리 클로저 행 및 형제 LexoRank를 재계산하여 페이지를 이동한다.
     */
    @Transactional
    public PageDetailResponse movePage(
            Long workspaceId,
            Long pageId,
            AuthenticatedUser actor,
            MovePageRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        PageEntity page = requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.VIEW);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.EDIT);

        Long targetParentId = request.targetParentId();
        if (targetParentId != null) {
            if (pageId.equals(targetParentId)) {
                throw new BusinessException(ErrorCode.PAGE_CYCLE_DETECTED);
            }
            requireActivePageInSpace(page.getSpaceId(), targetParentId);
            requirePagePermission(targetParentId, actor.userId(), PagePermissionType.VIEW);
            requirePagePermission(targetParentId, actor.userId(), PagePermissionType.EDIT);
            if (closureRepository.existsByIdAncestorIdAndIdDescendantId(pageId, targetParentId)) {
                throw new BusinessException(ErrorCode.PAGE_CYCLE_DETECTED);
            }
        }

        boolean parentChanged = !Objects.equals(page.getParentId(), targetParentId);
        if (parentChanged) {
            rebuildSubtreeClosure(pageId, targetParentId);
        }

        String newRankKey = computeMovedSiblingRank(
                page.getSpaceId(),
                targetParentId,
                parentChanged,
                pageId,
                request.prevSiblingId(),
                request.nextSiblingId(),
                page.getRankKey()
        );
        page.movePosition(targetParentId, newRankKey, actor.userId());
        pageRepository.flush();

        if (LexoRankCalculator.needsRebalance(newRankKey)) {
            rebalanceSiblings(page.getSpaceId(), targetParentId);
        }

        log.info("Wiki page moved: pageId={}, targetParentId={}, rankKey={}", pageId, targetParentId, newRankKey);
        return pageQueryMapper.selectPageDetail(pageId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 대상 페이지와 모든 하위 페이지를 일괄 보관 처리하고 삭제 이벤트를 발행한다.
     */
    @Transactional
    public void archivePage(Long workspaceId, Long pageId, AuthenticatedUser actor) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        PageEntity rootPage = requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.VIEW);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.EDIT);

        List<Long> subtreeIds = closureRepository.findByIdAncestorIdOrderByDepthAsc(pageId)
                .stream()
                .map(c -> c.getId().getDescendantId())
                .toList();

        List<PageEntity> subtreePages = pageRepository.findByIdIn(subtreeIds);
        for (PageEntity target : subtreePages) {
            if (!target.isArchived()) {
                target.archive(actor.userId());
                eventPublisher.publishEvent(new PageDeletedEvent(
                        workspaceId,
                        target.getId(),
                        target.getTitle(),
                        actor.userId(),
                        actor.displayName()
                ));
            }
        }
        log.info("Wiki page subtree archived: rootPageId={}, archivedCount={}, spaceId={}",
                rootPage.getId(), subtreePages.size(), rootPage.getSpaceId());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지의 전체 버전 이력 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<PageVersionResponse> listVersions(Long workspaceId, Long pageId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actorId, PagePermissionType.VIEW);
        return pageQueryMapper.selectPageVersions(pageId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 과거 버전의 내용을 덮어쓰지 않고 새로운 버전 스냅샷(versionNo + 1)으로 안전하게 복원한다.
     */
    @Transactional
    public PageDetailResponse restoreVersion(
            Long workspaceId,
            Long pageId,
            int targetVersionNo,
            AuthenticatedUser actor
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        PageEntity page = requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.VIEW);
        requirePagePermission(pageId, actor.userId(), PagePermissionType.EDIT);

        PageVersionEntity snapshot = versionRepository.findByPageIdAndVersionNo(pageId, targetVersionNo)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "버전 이력을 찾을 수 없습니다."));

        ValidatedTipTapContent validated = astValidator.validateAndExtract(snapshot.getContentJson());
        page.updateContent(snapshot.getTitle(), validated.normalizedJson(), validated.plainText(), actor.userId());
        pageRepository.flush();

        saveVersionSnapshot(page, "v" + targetVersionNo + " 버전에서 복원", actor.userId());
        publishSavedEvent(page, actor, false, validated);
        return pageQueryMapper.selectPageDetail(pageId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자의 자동 임시저장 초안을 저장하거나 갱신한다.
     */
    @Transactional
    public PageDraftResponse saveDraft(
            Long workspaceId,
            Long pageId,
            Long actorId,
            SaveDraftRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actorId, PagePermissionType.VIEW);
        requirePagePermission(pageId, actorId, PagePermissionType.EDIT);

        ValidatedTipTapContent validated = astValidator.validateAndExtract(request.contentJson());
        PageDraftEntity draft = draftRepository.findByPageIdAndUserId(pageId, actorId)
                .orElseGet(() -> PageDraftEntity.builder()
                        .pageId(pageId)
                        .userId(actorId)
                        .title(request.title().trim())
                        .contentJson(validated.normalizedJson())
                        .build());

        draft.updateDraft(request.title().trim(), validated.normalizedJson());
        PageDraftEntity saved = draftRepository.saveAndFlush(draft);
        return new PageDraftResponse(saved.getPageId(), saved.getTitle(), saved.getContentJson(), saved.getUpdatedAt());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 로그인 사용자의 페이지 임시저장 초안이 존재하면 조회한다.
     */
    @Transactional(readOnly = true)
    public PageDraftResponse getMyDraft(Long workspaceId, Long pageId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actorId, PagePermissionType.VIEW);

        return draftRepository.findByPageIdAndUserId(pageId, actorId)
                .map(d -> new PageDraftResponse(d.getPageId(), d.getTitle(), d.getContentJson(), d.getUpdatedAt()))
                .orElse(null);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지의 명시적 조회·편집 제한 사용자 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<PagePermissionResponse> listPermissions(Long workspaceId, Long pageId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actorId, PagePermissionType.VIEW);
        return pageQueryMapper.selectPagePermissions(pageId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지별 조회·편집 접근 제한 목록을 갱신하며 설정자 본인의 자기 잠금을 방지한다.
     */
    @Transactional
    public List<PagePermissionResponse> updatePermissions(
            Long workspaceId,
            Long pageId,
            Long actorId,
            UpdatePagePermissionsRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireActivePageInWorkspace(workspaceId, pageId);
        requirePagePermission(pageId, actorId, PagePermissionType.VIEW);
        requirePagePermission(pageId, actorId, PagePermissionType.EDIT);

        permissionRepository.deleteByPageIdAndPermissionType(pageId, request.permissionType());

        if (!request.allowedUserIds().isEmpty()) {
            Set<Long> uniqueUsers = new LinkedHashSet<>(request.allowedUserIds());
            // Keep the actor in the restriction allowlist to prevent accidental self-lockout.
            uniqueUsers.add(actorId);

            List<PagePermissionEntity> entities = new ArrayList<>();
            for (Long targetUserId : uniqueUsers) {
                if (!accessControlPort.isWorkspaceMember(workspaceId, targetUserId)) {
                    throw new BusinessException(ErrorCode.FORBIDDEN, "워크스페이스 멤버만 페이지 권한에 추가할 수 있습니다.");
                }
                entities.add(PagePermissionEntity.builder()
                        .pageId(pageId)
                        .userId(targetUserId)
                        .permissionType(request.permissionType())
                        .build());
            }
            permissionRepository.saveAll(entities);
        }

        log.info("Page permissions updated: pageId={}, type={}, restrictedCount={}",
                pageId, request.permissionType(), request.allowedUserIds().size());
        return pageQueryMapper.selectPagePermissions(pageId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 조상 페이지 포함 상속 ACL 규칙에 따라 사용자의 VIEW 또는 EDIT 권한을 검증한다.
     */
    public void requirePagePermission(Long pageId, Long userId, PagePermissionType permissionType) {
        int blockedCount = pageQueryMapper.countBlockedAncestors(pageId, userId, permissionType);
        if (blockedCount > 0) {
            log.warn("Wiki page access denied by inherited ACL: pageId={}, userId={}, type={}",
                    pageId, userId, permissionType);
            throw new BusinessException(ErrorCode.FORBIDDEN, "페이지 접근 제한 설정에 의해 권한이 거부되었습니다.");
        }
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 예외를 발생시키지 않고 상속 ACL 기준 페이지 접근 가능 여부를 반환한다(SSE 필터링 전용).
     */
    @Transactional(readOnly = true)
    public boolean canAccessPage(Long pageId, Long userId, PagePermissionType permissionType) {
        return pageQueryMapper.countBlockedAncestors(pageId, userId, permissionType) == 0;
    }

    private void insertClosureRowsForNewPage(Long newPageId, Long parentId) {
        List<PageClosureEntity> closures = new ArrayList<>();
        closures.add(new PageClosureEntity(newPageId, newPageId, 0));
        if (parentId != null) {
            List<PageClosureEntity> parentAncestors = closureRepository.findByIdDescendantIdOrderByDepthAsc(parentId);
            for (PageClosureEntity ancestor : parentAncestors) {
                closures.add(new PageClosureEntity(
                        ancestor.getId().getAncestorId(),
                        newPageId,
                        ancestor.getDepth() + 1
                ));
            }
        }
        closureRepository.saveAll(closures);
    }

    private void rebuildSubtreeClosure(Long movingPageId, Long newParentId) {
        List<PageClosureEntity> subtreeRows = closureRepository.findByIdAncestorIdOrderByDepthAsc(movingPageId);
        List<Long> subtreeIds = subtreeRows.stream()
                .map(c -> c.getId().getDescendantId())
                .toList();

        List<Long> oldOutsideAncestorIds = closureRepository.findByIdDescendantIdOrderByDepthAsc(movingPageId)
                .stream()
                .filter(c -> c.getDepth() > 0)
                .map(c -> c.getId().getAncestorId())
                .toList();

        if (!oldOutsideAncestorIds.isEmpty()) {
            closureRepository.deleteByAncestorIdsAndDescendantIds(oldOutsideAncestorIds, subtreeIds);
        }

        if (newParentId != null) {
            List<PageClosureEntity> newParentAncestors = closureRepository
                    .findByIdDescendantIdOrderByDepthAsc(newParentId);
            List<PageClosureEntity> newLinks = new ArrayList<>(newParentAncestors.size() * subtreeRows.size());
            for (PageClosureEntity ancestor : newParentAncestors) {
                for (PageClosureEntity sub : subtreeRows) {
                    newLinks.add(new PageClosureEntity(
                            ancestor.getId().getAncestorId(),
                            sub.getId().getDescendantId(),
                            ancestor.getDepth() + 1 + sub.getDepth()
                    ));
                }
            }
            closureRepository.saveAll(newLinks);
        }
    }

    private String computeMovedSiblingRank(
            Long spaceId,
            Long targetParentId,
            boolean parentChanged,
            Long movingPageId,
            Long prevSiblingId,
            Long nextSiblingId,
            String currentRank
    ) {
        if (prevSiblingId == null && nextSiblingId == null) {
            if (!parentChanged) {
                return currentRank;
            }
            String maxRank = pageRepository.findMaxSiblingRankKey(spaceId, targetParentId).orElse(null);
            return (maxRank == null) ? LexoRankCalculator.initialRank() : LexoRankCalculator.between(maxRank, null);
        }
        String prevRank = null;
        if (prevSiblingId != null && !prevSiblingId.equals(movingPageId)) {
            prevRank = requireActivePageInSpace(spaceId, prevSiblingId).getRankKey();
        }
        String nextRank = null;
        if (nextSiblingId != null && !nextSiblingId.equals(movingPageId)) {
            nextRank = requireActivePageInSpace(spaceId, nextSiblingId).getRankKey();
        }
        if (prevRank == null && nextRank == null) {
            return currentRank;
        }
        return LexoRankCalculator.between(prevRank, nextRank);
    }

    private void rebalanceSiblings(Long spaceId, Long parentId) {
        List<PageEntity> siblings = pageRepository
                .findBySpaceIdAndParentIdAndArchivedFalseOrderByRankKeyAscIdAsc(spaceId, parentId);
        List<String> balanced = LexoRankCalculator.generateBalancedRanks(siblings.size());
        for (int i = 0; i < siblings.size(); i++) {
            siblings.get(i).assignRankKey(balanced.get(i));
        }
        log.info("Rebalanced wiki page ranks: spaceId={}, parentId={}, count={}",
                spaceId, parentId, siblings.size());
    }

    private void saveVersionSnapshot(PageEntity page, String summary, Long actorId) {
        versionRepository.save(PageVersionEntity.builder()
                .pageId(page.getId())
                .versionNo(page.getVersionNo())
                .title(page.getTitle())
                .contentJson(page.getContentJson())
                .changeSummary(summary)
                .createdBy(actorId)
                .build());
    }

    private void publishSavedEvent(
            PageEntity page,
            AuthenticatedUser actor,
            boolean created,
            ValidatedTipTapContent validated
    ) {
        eventPublisher.publishEvent(new PageSavedEvent(
                page.getWorkspaceId(),
                page.getSpaceId(),
                page.getId(),
                page.getTitle(),
                actor.userId(),
                actor.displayName(),
                created,
                validated.embeddedIssueKeys(),
                validated.linkedPageIds(),
                validated.mentionedUserIds()
        ));
    }

    private SpaceEntity requireSpaceInWorkspace(Long workspaceId, Long spaceId) {
        return spaceRepository.findByIdAndWorkspaceId(spaceId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "스페이스를 찾을 수 없습니다."));
    }

    private PageEntity requireActivePageInSpace(Long spaceId, Long pageId) {
        return pageRepository.findByIdAndSpaceIdAndArchivedFalse(pageId, spaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "페이지를 찾을 수 없습니다."));
    }

    private PageEntity requireActivePageInWorkspace(Long workspaceId, Long pageId) {
        return pageRepository.findByIdAndWorkspaceIdAndArchivedFalse(pageId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "페이지를 찾을 수 없습니다."));
    }
}
