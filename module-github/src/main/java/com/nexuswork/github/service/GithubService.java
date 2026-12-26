package com.nexuswork.github.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AesGcmCryptoService;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.github.client.GithubClientPort;
import com.nexuswork.github.domain.GithubBranchLinkEntity;
import com.nexuswork.github.domain.GithubIntegrationEntity;
import com.nexuswork.github.domain.GithubRepoBindingEntity;
import com.nexuswork.github.dto.GithubDtos.BindRepoRequest;
import com.nexuswork.github.dto.GithubDtos.BranchLinkResponse;
import com.nexuswork.github.dto.GithubDtos.CreateIntegrationRequest;
import com.nexuswork.github.dto.GithubDtos.CreateIssueBranchRequest;
import com.nexuswork.github.dto.GithubDtos.GenerateReleaseNotesRequest;
import com.nexuswork.github.dto.GithubDtos.IntegrationResponse;
import com.nexuswork.github.dto.GithubDtos.IssueDevPanelResponse;
import com.nexuswork.github.dto.GithubDtos.PrIssueSummaryRow;
import com.nexuswork.github.dto.GithubDtos.RepoBindingResponse;
import com.nexuswork.github.mapper.GithubQueryMapper;
import com.nexuswork.github.repository.GithubBranchLinkRepository;
import com.nexuswork.github.repository.GithubIntegrationRepository;
import com.nexuswork.github.repository.GithubRepoBindingRepository;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.ProjectEntity;
import com.nexuswork.tracker.domain.SprintEntity;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.mapper.IssueQueryMapper;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.ProjectRepository;
import com.nexuswork.tracker.repository.SprintRepository;
import com.nexuswork.tracker.repository.WorkflowStatusRepository;
import com.nexuswork.wiki.dto.PageDtos.CreatePageRequest;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
import com.nexuswork.wiki.service.PageService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub 연동 자격 증명 관리, 저장소 바인딩, 브랜치 생성, 개발 현황 조회 및 지식 베이스 릴리즈 노트 자동 생성을 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GithubService {

    private static final Pattern REPO_FULL_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$");

    private final GithubIntegrationRepository integrationRepository;
    private final GithubRepoBindingRepository bindingRepository;
    private final GithubBranchLinkRepository branchLinkRepository;
    private final GithubQueryMapper githubQueryMapper;
    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final IssueQueryMapper issueQueryMapper;
    private final WorkflowStatusRepository statusRepository;
    private final PageService pageService;
    private final GithubClientPort githubClientPort;
    private final AesGcmCryptoService cryptoService;
    private final AccessControlPort accessControlPort;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: GitHub PAT와 Webhook Secret을 AES-256-GCM으로 암호화하여 연동 설정을 등록한다.
     */
    @Transactional
    public IntegrationResponse createIntegration(Long workspaceId, Long actorId, CreateIntegrationRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        String trimmedName = request.name().trim();
        if (integrationRepository.existsByWorkspaceIdAndNameIgnoreCase(workspaceId, trimmedName)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 존재하는 연동 이름입니다: " + trimmedName);
        }

        GithubIntegrationEntity saved = integrationRepository.save(GithubIntegrationEntity.builder()
                .workspaceId(workspaceId)
                .name(trimmedName)
                .githubOwner(request.githubOwner().trim())
                .accessTokenEnc(cryptoService.encrypt(request.accessToken().trim()))
                .tokenMasked(cryptoService.maskSecret(request.accessToken()))
                .webhookSecretEnc(cryptoService.encrypt(request.webhookSecret().trim()))
                .secretMasked(cryptoService.maskSecret(request.webhookSecret()))
                .createdBy(actorId)
                .build());

        log.info("GitHub integration created: workspaceId={}, integrationId={}", workspaceId, saved.getId());
        return toIntegrationResponse(saved);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스에 등록된 마스킹된 GitHub 연동 설정 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<IntegrationResponse> listIntegrations(Long workspaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        return integrationRepository.findByWorkspaceIdOrderByIdAsc(workspaceId)
                .stream()
                .map(this::toIntegrationResponse)
                .toList();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 트래커 프로젝트와 GitHub 저장소를 연결하고 기본 자동 상태 전이 매핑을 설정한다.
     */
    @Transactional
    public RepoBindingResponse bindRepository(Long workspaceId, Long actorId, BindRepoRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        integrationRepository.findByIdAndWorkspaceId(request.integrationId(), workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "GitHub 연동을 찾을 수 없습니다."));
        ProjectEntity project = projectRepository.findByIdAndWorkspaceId(request.projectId(), workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));

        String normalizedRepo = request.repoFullName().trim();
        if (!REPO_FULL_NAME_PATTERN.matcher(normalizedRepo).matches() || normalizedRepo.contains("..")) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "유효하지 않은 GitHub 저장소 형식입니다(owner/repo).");
        }
        if (bindingRepository.existsByWorkspaceIdAndProjectIdAndRepoFullNameIgnoreCase(
                workspaceId, project.getId(), normalizedRepo)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 바인딩된 저장소입니다: " + normalizedRepo);
        }

        List<WorkflowStatusEntity> statuses = statusRepository.findByProjectIdOrderBySortOrderAscIdAsc(project.getId());
        Long inProgressId = request.inProgressStatusId() != null
                ? request.inProgressStatusId()
                : findFirstStatusByCategory(statuses, StatusCategory.IN_PROGRESS, 0);
        Long reviewId = request.reviewStatusId() != null
                ? request.reviewStatusId()
                : findReviewOrInProgress(statuses, inProgressId);
        Long doneId = request.doneStatusId() != null
                ? request.doneStatusId()
                : findFirstStatusByCategory(statuses, StatusCategory.DONE, 0);

        GithubRepoBindingEntity saved = bindingRepository.save(GithubRepoBindingEntity.builder()
                .workspaceId(workspaceId)
                .integrationId(request.integrationId())
                .projectId(project.getId())
                .repoFullName(normalizedRepo)
                .defaultBranch(request.defaultBranch())
                .autoTransition(request.autoTransition())
                .inProgressStatusId(inProgressId)
                .reviewStatusId(reviewId)
                .doneStatusId(doneId)
                .build());

        log.info("GitHub repo bound: workspaceId={}, projectId={}, repo={}",
                workspaceId, project.getId(), normalizedRepo);

        return new RepoBindingResponse(
                saved.getId(),
                saved.getWorkspaceId(),
                saved.getIntegrationId(),
                saved.getProjectId(),
                project.getProjectKey(),
                saved.getRepoFullName(),
                saved.getDefaultBranch(),
                saved.isAutoTransition(),
                saved.getInProgressStatusId(),
                saved.getReviewStatusId(),
                saved.getDoneStatusId(),
                "/api/v1/webhooks/github/" + saved.getId(),
                saved.getCreatedAt()
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 내 저장소 바인딩 목록을 단일 MyBatis 조인 쿼리로 조회한다.
     */
    @Transactional(readOnly = true)
    public List<RepoBindingResponse> listRepoBindings(Long workspaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        return githubQueryMapper.selectRepoBindingsByWorkspace(workspaceId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 상세 드로어에서 표시할 연결 브랜치, Pull Request, 커밋 개발 현황을 조회한다.
     */
    @Transactional(readOnly = true)
    public IssueDevPanelResponse getIssueDevPanel(Long workspaceId, Long issueId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        issueRepository.findById(issueId)
                .filter(i -> i.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        return new IssueDevPanelResponse(
                issueId,
                githubQueryMapper.selectBranchesByIssueId(issueId),
                githubQueryMapper.selectPullRequestsByIssueId(issueId),
                githubQueryMapper.selectCommitsByIssueId(issueId)
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: DB 트랜잭션 외부에서 GitHub API 브랜치를 생성하고 결과를 안전하게 저장한다.
     */
    public BranchLinkResponse createIssueBranch(
            Long workspaceId,
            Long issueId,
            Long actorId,
            CreateIssueBranchRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);

        IssueEntity issue = issueRepository.findById(issueId)
                .filter(i -> i.getWorkspaceId().equals(workspaceId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));
        GithubRepoBindingEntity binding = bindingRepository
                .findByIdAndWorkspaceId(request.repoBindingId(), workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "저장소 바인딩을 찾을 수 없습니다."));

        if (!binding.getProjectId().equals(issue.getProjectId())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "이슈와 바인딩된 프로젝트가 일치하지 않습니다.");
        }

        String branchName = resolveBranchName(issue, request.branchName());
        if (branchLinkRepository.existsByRepoBindingIdAndBranchName(binding.getId(), branchName)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 브랜치명입니다: " + branchName);
        }

        String baseBranch = (request.baseBranch() != null && !request.baseBranch().isBlank())
                ? request.baseBranch().trim()
                : binding.getDefaultBranch();
        String branchUrl = "https://github.com/" + binding.getRepoFullName() + "/tree/" + branchName;

        // Perform external HTTP call outside any open DB transaction to avoid holding DB connections.
        if (request.createRemoteOnGithub()) {
            GithubIntegrationEntity integration = integrationRepository.findById(binding.getIntegrationId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
            String token = cryptoService.decrypt(integration.getAccessTokenEnc());
            branchUrl = githubClientPort.createBranch(token, binding.getRepoFullName(), baseBranch, branchName);
        }

        String finalBranchUrl = branchUrl;
        GithubBranchLinkEntity saved = Objects.requireNonNull(transactionTemplate.execute(status ->
                branchLinkRepository.save(
                        GithubBranchLinkEntity.builder()
                                .workspaceId(workspaceId)
                                .repoBindingId(binding.getId())
                                .issueId(issue.getId())
                                .branchName(branchName)
                                .htmlUrl(finalBranchUrl)
                                .createdBy(actorId)
                                .build()
                )
        ));

        log.info("Branch linked to issue: issueKey={}, branchName={}, remote={}",
                issue.getIssueKey(), branchName, request.createRemoteOnGithub());

        return new BranchLinkResponse(
                saved.getId(),
                saved.getRepoBindingId(),
                binding.getRepoFullName(),
                saved.getBranchName(),
                saved.getHtmlUrl(),
                saved.getCreatedAt()
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 스프린트 이슈와 연결된 Pull Request 요약을 묶어 지식 베이스 릴리즈 노트 페이지를 자동 생성한다.
     */
    @Transactional
    public PageDetailResponse generateSprintReleaseNotes(
            Long workspaceId,
            AuthenticatedUser actor,
            GenerateReleaseNotesRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);

        SprintEntity sprint = sprintRepository.findById(request.sprintId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "스프린트를 찾을 수 없습니다."));
        ProjectEntity project = projectRepository.findByIdAndWorkspaceId(sprint.getProjectId(), workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));

        List<IssueSummaryResponse> sprintIssues = issueQueryMapper.selectProjectIssues(
                project.getId(), sprint.getId(), false, null, null, null, 200, 0
        );
        List<Long> issueIds = sprintIssues.stream().map(IssueSummaryResponse::id).toList();
        Map<Long, List<PrIssueSummaryRow>> prByIssue = new HashMap<>();
        if (!issueIds.isEmpty()) {
            for (PrIssueSummaryRow prRow : githubQueryMapper.selectPullRequestsByIssueIds(issueIds)) {
                prByIssue.computeIfAbsent(prRow.issueId(), ignored -> new ArrayList<>()).add(prRow);
            }
        }

        String pageTitle = (request.customTitle() != null && !request.customTitle().isBlank())
                ? request.customTitle().trim()
                : "[" + project.getProjectKey() + "] " + sprint.getName() + " 릴리즈 노트";
        String contentJson = buildReleaseNoteTipTapJson(sprint, sprintIssues, prByIssue);

        return pageService.createPage(
                workspaceId,
                request.spaceId(),
                actor,
                new CreatePageRequest(null, pageTitle, contentJson)
        );
    }

    private String buildReleaseNoteTipTapJson(
            SprintEntity sprint,
            List<IssueSummaryResponse> issues,
            Map<Long, List<PrIssueSummaryRow>> prByIssue
    ) {
        List<Map<String, Object>> content = new ArrayList<>();
        content.add(Map.of(
                "type", "heading",
                "attrs", Map.of("level", 1),
                "content", List.of(Map.of("type", "text", "text", sprint.getName() + " 배포 요약"))
        ));
        content.add(Map.of(
                "type", "paragraph",
                "content", List.of(Map.of(
                        "type", "text",
                        "text", "스프린트 포함 이슈 총 " + issues.size() + "건과 연계된 GitHub PR 현황을 정리한 자동 생성 문서입니다."
                ))
        ));

        for (IssueSummaryResponse issue : issues) {
            content.add(Map.of(
                    "type", "workIssueEmbed",
                    "attrs", Map.of("issueKey", issue.issueKey(), "title", issue.title())
            ));
            List<PrIssueSummaryRow> linkedPrs = prByIssue.getOrDefault(issue.id(), List.of());
            if (!linkedPrs.isEmpty()) {
                List<Map<String, Object>> listItems = new ArrayList<>();
                for (PrIssueSummaryRow pr : linkedPrs) {
                    String prStatus = pr.merged() ? "MERGED" : pr.state();
                    listItems.add(Map.of(
                            "type", "listItem",
                            "content", List.of(Map.of(
                                    "type", "paragraph",
                                    "content", List.of(Map.of(
                                            "type", "text",
                                            "text", "PR #" + pr.prNumber() + " [" + prStatus + "] " + pr.title(),
                                            "marks", List.of(Map.of("type", "link", "attrs", Map.of("href", pr.htmlUrl())))
                                    ))
                            ))
                    ));
                }
                content.add(Map.of("type", "bulletList", "content", listItems));
            }
        }

        try {
            return objectMapper.writeValueAsString(Map.of("type", "doc", "content", content));
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "릴리즈 노트 문서 생성에 실패했습니다.");
        }
    }

    private String resolveBranchName(IssueEntity issue, String requestedName) {
        if (requestedName != null && !requestedName.isBlank()) {
            return requestedName.trim().replaceAll("\\s+", "-");
        }
        String slug = issue.getTitle()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (slug.isBlank()) {
            slug = "task";
        }
        if (slug.length() > 36) {
            slug = slug.substring(0, 36);
        }
        return "feature/" + issue.getIssueKey() + "-" + slug;
    }

    private Long findFirstStatusByCategory(
            List<WorkflowStatusEntity> statuses,
            StatusCategory category,
            int indexFromMatches
    ) {
        List<WorkflowStatusEntity> matched = statuses.stream()
                .filter(s -> s.getCategory() == category)
                .toList();
        if (matched.isEmpty()) {
            return null;
        }
        return matched.get(Math.min(indexFromMatches, matched.size() - 1)).getId();
    }

    private Long findReviewOrInProgress(List<WorkflowStatusEntity> statuses, Long fallbackId) {
        return statuses.stream()
                .filter(s -> s.getCategory() == StatusCategory.IN_PROGRESS
                        && (s.getName().contains("리뷰") || s.getName().toLowerCase(Locale.ROOT).contains("review")))
                .map(WorkflowStatusEntity::getId)
                .findFirst()
                .orElse(fallbackId);
    }

    private IntegrationResponse toIntegrationResponse(GithubIntegrationEntity entity) {
        return new IntegrationResponse(
                entity.getId(),
                entity.getWorkspaceId(),
                entity.getName(),
                entity.getGithubOwner(),
                entity.getTokenMasked(),
                entity.getSecretMasked(),
                entity.getCreatedAt()
        );
    }
}
