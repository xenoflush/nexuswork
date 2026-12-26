package com.nexuswork.github.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.IssueActivityEvent;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AesGcmCryptoService;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.github.domain.GithubBranchLinkEntity;
import com.nexuswork.github.domain.GithubCommitLinkEntity;
import com.nexuswork.github.domain.GithubIntegrationEntity;
import com.nexuswork.github.domain.GithubPrIssueLinkEntity;
import com.nexuswork.github.domain.GithubPrIssueLinkId;
import com.nexuswork.github.domain.GithubPullRequestEntity;
import com.nexuswork.github.domain.GithubRepoBindingEntity;
import com.nexuswork.github.domain.GithubWebhookDeliveryEntity;
import com.nexuswork.github.dto.GithubDtos.SimulateWebhookRequest;
import com.nexuswork.github.dto.GithubDtos.WebhookProcessResult;
import com.nexuswork.github.repository.GithubBranchLinkRepository;
import com.nexuswork.github.repository.GithubCommitLinkRepository;
import com.nexuswork.github.repository.GithubIntegrationRepository;
import com.nexuswork.github.repository.GithubPrIssueLinkRepository;
import com.nexuswork.github.repository.GithubPullRequestRepository;
import com.nexuswork.github.repository.GithubRepoBindingRepository;
import com.nexuswork.github.repository.GithubWebhookDeliveryRepository;
import com.nexuswork.tracker.domain.IssueCommentEntity;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import com.nexuswork.tracker.repository.IssueCommentRepository;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.WorkflowStatusRepository;
import com.nexuswork.tracker.repository.WorkflowTransitionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub Webhook HMAC-SHA256 서명 검증, Delivery ID 멱등성 제어, 스마트 커밋/PR 매핑 및 역행 방지 자동 상태 전이를 수행한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GithubWebhookService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Pattern ISSUE_KEY_PATTERN = Pattern.compile("\\b([A-Z][A-Z0-9]{1,9}-\\d+)\\b");
    private static final Pattern NEXUS_COMMENT_MARKER_PATTERN = Pattern.compile("<!--\\s*nexus-comment-id:(\\d+)\\s*-->");
    private static final String EXTERNAL_SOURCE_GITHUB = "GITHUB";
    private static final Long BOT_ACTOR_ID = 0L;
    private static final String BOT_ACTOR_NAME = "GitHub Bot";

    private final GithubRepoBindingRepository bindingRepository;
    private final GithubIntegrationRepository integrationRepository;
    private final GithubPullRequestRepository pullRequestRepository;
    private final GithubPrIssueLinkRepository prIssueLinkRepository;
    private final GithubCommitLinkRepository commitLinkRepository;
    private final GithubBranchLinkRepository branchLinkRepository;
    private final GithubWebhookDeliveryRepository deliveryRepository;
    private final IssueRepository issueRepository;
    private final IssueCommentRepository commentRepository;
    private final WorkflowStatusRepository statusRepository;
    private final WorkflowTransitionRepository transitionRepository;
    private final AesGcmCryptoService cryptoService;
    private final AccessControlPort accessControlPort;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 수신된 Webhook 바이트 페이로드의 HMAC 서명을 검증하고 중복 배송 차단 후 이벤트를 처리한다.
     */
    @Transactional
    public WebhookProcessResult verifyAndProcess(
            Long bindingId,
            String deliveryId,
            String eventType,
            String signatureHeader,
            byte[] rawPayload
    ) {
        GithubRepoBindingEntity binding = bindingRepository.findById(bindingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "저장소 바인딩을 찾을 수 없습니다."));
        GithubIntegrationEntity integration = integrationRepository.findById(binding.getIntegrationId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "GitHub 연동 정보를 찾을 수 없습니다."));

        String webhookSecret = cryptoService.decrypt(integration.getWebhookSecretEnc());
        verifyHmacSignature(webhookSecret, rawPayload, signatureHeader);

        String resolvedDeliveryId = (deliveryId != null && !deliveryId.isBlank())
                ? deliveryId.trim()
                : UUID.randomUUID().toString();
        if (deliveryRepository.existsById(resolvedDeliveryId)) {
            log.info("Ignored duplicate GitHub webhook delivery: bindingId={}, deliveryId={}",
                    bindingId, resolvedDeliveryId);
            return new WebhookProcessResult(true, true, 0, "중복 Webhook 이벤트가 무시되었습니다.");
        }
        deliveryRepository.saveAndFlush(new GithubWebhookDeliveryEntity(
                resolvedDeliveryId, eventType, binding.getRepoFullName()
        ));

        JsonNode payload = parseJson(rawPayload);
        int linkedCount = switch (eventType) {
            case "pull_request" -> handlePullRequestEvent(binding, payload);
            case "push" -> handlePushEvent(binding, payload);
            case "create" -> handleCreateEvent(binding, payload);
            case "check_suite" -> handleCheckSuiteEvent(binding, payload);
            case "issue_comment" -> handlePrCommentEvent(binding, integration, payload, false);
            case "pull_request_review_comment" -> handlePrCommentEvent(binding, integration, payload, true);
            default -> 0;
        };

        log.info("Processed GitHub webhook: bindingId={}, eventType={}, linkedIssues={}",
                bindingId, eventType, linkedCount);
        return new WebhookProcessResult(true, false, linkedCount, "Webhook 처리 완료: " + eventType);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: IntelliJ 로컬 환경에서 실제 서명·멱등성·자동 전이 파이프라인을 검증하기 위한 Webhook 시뮬레이터를 실행한다.
     */
    @Transactional
    public WebhookProcessResult simulateWebhook(
            Long workspaceId,
            Long bindingId,
            AuthenticatedUser actor,
            SimulateWebhookRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        GithubRepoBindingEntity binding = bindingRepository.findByIdAndWorkspaceId(bindingId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "저장소 바인딩을 찾을 수 없습니다."));
        GithubIntegrationEntity integration = integrationRepository.findById(binding.getIntegrationId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "GitHub 연동 정보를 찾을 수 없습니다."));

        String normalizedKey = request.issueKey().trim().toUpperCase(Locale.ROOT);
        IssueEntity issue = issueRepository.findByWorkspaceIdAndIssueKey(workspaceId, normalizedKey)
                .filter(i -> i.getProjectId().equals(binding.getProjectId()))
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.RESOURCE_NOT_FOUND,
                        "해당 바인딩 프로젝트에서 이슈를 찾을 수 없습니다: " + normalizedKey
                ));

        String scenario = request.scenario().trim().toUpperCase(Locale.ROOT);
        String eventType;
        Map<String, Object> payloadMap;
        int prNum = 100 + (int) issue.getIssueSeq();
        String branchName = "feature/" + normalizedKey + "-impl";
        String author = (request.authorLogin() != null && !request.authorLogin().isBlank())
                ? request.authorLogin().trim()
                : "dev-bot";
        String prTitle = (request.prTitle() != null && !request.prTitle().isBlank())
                ? request.prTitle().trim()
                : "[" + normalizedKey + "] " + issue.getTitle();

        switch (scenario) {
            case "PR_OPEN" -> {
                eventType = "pull_request";
                payloadMap = buildPrPayload("opened", prNum, prTitle, "open", false, false,
                        branchName, binding.getDefaultBranch(), author, binding.getRepoFullName(), normalizedKey);
            }
            case "PR_REVIEW" -> {
                eventType = "pull_request";
                payloadMap = buildPrPayload("review_requested", prNum, prTitle, "open", false, false,
                        branchName, binding.getDefaultBranch(), author, binding.getRepoFullName(), normalizedKey);
            }
            case "PR_MERGE" -> {
                eventType = "pull_request";
                payloadMap = buildPrPayload("closed", prNum, prTitle, "closed", false, true,
                        branchName, binding.getDefaultBranch(), author, binding.getRepoFullName(), normalizedKey);
            }
            case "PUSH_COMMIT" -> {
                eventType = "push";
                String sha = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
                payloadMap = Map.of(
                        "ref", "refs/heads/" + branchName,
                        "commits", List.of(Map.of(
                                "id", sha,
                                "message", "[" + normalizedKey + "] 구현 및 테스트 코드 추가",
                                "url", "https://github.com/" + binding.getRepoFullName() + "/commit/" + sha,
                                "timestamp", Instant.now().toString(),
                                "author", Map.of("name", actor.displayName())
                        ))
                );
            }
            case "CREATE_BRANCH" -> {
                eventType = "create";
                payloadMap = Map.of("ref_type", "branch", "ref", branchName);
            }
            case "PR_COMMENT" -> {
                eventType = "issue_comment";
                String simulatedBody = (request.commentBody() != null && !request.commentBody().isBlank())
                        ? request.commentBody().trim()
                        : "[" + normalizedKey + "] GitHub PR 리뷰 코멘트가 동기화되었습니다.";
                long simulatedExternalId = Math.abs(UUID.randomUUID().getMostSignificantBits());
                if (simulatedExternalId == 0L) {
                    simulatedExternalId = System.currentTimeMillis();
                }
                payloadMap = Map.of(
                        "action", "created",
                        "issue", Map.of(
                                "number", prNum,
                                "pull_request", Map.of(
                                        "url", "https://github.com/" + binding.getRepoFullName() + "/pull/" + prNum
                                )
                        ),
                        "comment", Map.of(
                                "id", simulatedExternalId,
                                "body", simulatedBody,
                                "user", Map.of("login", author)
                        )
                );
            }
            default -> throw new BusinessException(ErrorCode.INVALID_INPUT, "지원하지 않는 시뮬레이션 시나리오입니다: " + scenario);
        }

        byte[] rawBytes;
        try {
            rawBytes = objectMapper.writeValueAsBytes(payloadMap);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "시뮬레이션 페이로드 직렬화에 실패했습니다.");
        }

        String secret = cryptoService.decrypt(integration.getWebhookSecretEnc());
        String signature = computeHmacHeader(secret, rawBytes);
        return verifyAndProcess(bindingId, UUID.randomUUID().toString(), eventType, signature, rawBytes);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: HMAC-SHA256 서명 헤더를 상수 시간 비교로 검증한다.
     */
    public void verifyHmacSignature(String secret, byte[] payload, String signatureHeader) {
        if (signatureHeader == null || !signatureHeader.startsWith("sha256=")) {
            throw new BusinessException(ErrorCode.GITHUB_SIGNATURE_INVALID);
        }
        String expected = computeHmacHeader(secret, payload);
        boolean matched = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().getBytes(StandardCharsets.UTF_8)
        );
        if (!matched) {
            log.warn("Rejected GitHub webhook due to signature mismatch");
            throw new BusinessException(ErrorCode.GITHUB_SIGNATURE_INVALID);
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 텍스트(브랜치명·커밋·PR 본문)에서 작업 이슈 키 목록을 추출한다.
     */
    public Set<String> extractIssueKeys(String... texts) {
        Set<String> keys = new LinkedHashSet<>();
        if (texts == null) {
            return keys;
        }
        for (String text : texts) {
            if (text == null || text.isBlank()) {
                continue;
            }
            Matcher matcher = ISSUE_KEY_PATTERN.matcher(text.toUpperCase(Locale.ROOT));
            while (matcher.find()) {
                keys.add(matcher.group(1));
            }
        }
        return keys;
    }

    private int handlePullRequestEvent(GithubRepoBindingEntity binding, JsonNode root) {
        String action = root.path("action").asText("");
        JsonNode prNode = root.path("pull_request");
        int prNumber = root.path("number").asInt(prNode.path("number").asInt(0));
        if (prNumber <= 0 || prNode.isMissingNode()) {
            return 0;
        }

        String title = prNode.path("title").asText("PR #" + prNumber);
        String body = prNode.path("body").asText("");
        String state = prNode.path("state").asText("open").toUpperCase(Locale.ROOT);
        boolean draft = prNode.path("draft").asBoolean(false);
        boolean merged = prNode.path("merged").asBoolean(false);
        String headBranch = prNode.path("head").path("ref").asText("");
        String baseBranch = prNode.path("base").path("ref").asText(binding.getDefaultBranch());
        String authorLogin = prNode.path("user").path("login").asText("unknown");
        String htmlUrl = prNode.path("html_url")
                .asText("https://github.com/" + binding.getRepoFullName() + "/pull/" + prNumber);

        GithubPullRequestEntity pr = pullRequestRepository
                .findByRepoBindingIdAndPrNumber(binding.getId(), prNumber)
                .orElseGet(() -> GithubPullRequestEntity.builder()
                        .workspaceId(binding.getWorkspaceId())
                        .repoBindingId(binding.getId())
                        .prNumber(prNumber)
                        .title(title)
                        .state(state)
                        .draft(draft)
                        .merged(merged)
                        .headBranch(headBranch)
                        .baseBranch(baseBranch)
                        .authorLogin(authorLogin)
                        .htmlUrl(htmlUrl)
                        .checkStatus("UNKNOWN")
                        .build());

        pr.syncFromWebhook(title, state, draft, merged, htmlUrl);
        GithubPullRequestEntity savedPr = pullRequestRepository.saveAndFlush(pr);

        Set<String> keys = extractIssueKeys(headBranch, title, body);
        List<IssueEntity> matchedIssues = findProjectScopedIssues(binding, keys);

        List<GithubPrIssueLinkEntity> newLinks = new ArrayList<>();
        for (IssueEntity issue : matchedIssues) {
            GithubPrIssueLinkId linkId = new GithubPrIssueLinkId(savedPr.getId(), issue.getId());
            if (!prIssueLinkRepository.existsById(linkId)) {
                newLinks.add(new GithubPrIssueLinkEntity(savedPr.getId(), issue.getId()));
            }
            if (!headBranch.isBlank()
                    && !branchLinkRepository.existsByRepoBindingIdAndBranchName(binding.getId(), headBranch)) {
                branchLinkRepository.save(GithubBranchLinkEntity.builder()
                        .workspaceId(binding.getWorkspaceId())
                        .repoBindingId(binding.getId())
                        .issueId(issue.getId())
                        .branchName(headBranch)
                        .htmlUrl("https://github.com/" + binding.getRepoFullName() + "/tree/" + headBranch)
                        .build());
            }
        }
        if (!newLinks.isEmpty()) {
            prIssueLinkRepository.saveAll(newLinks);
        }

        if (binding.isAutoTransition() && !matchedIssues.isEmpty()) {
            Long targetStatusId = resolveTargetStatusForPrAction(binding, action, draft, merged);
            if (targetStatusId != null) {
                applyAutoTransitionBatch(binding, matchedIssues, targetStatusId, "PR #" + prNumber + " (" + action + ")");
            }
        }
        return matchedIssues.size();
    }

    private int handlePushEvent(GithubRepoBindingEntity binding, JsonNode root) {
        String ref = root.path("ref").asText("");
        String branchName = ref.startsWith("refs/heads/") ? ref.substring("refs/heads/".length()) : ref;
        JsonNode commitsNode = root.path("commits");
        if (!commitsNode.isArray()) {
            return 0;
        }

        Set<String> allKeys = extractIssueKeys(branchName);
        for (JsonNode commit : commitsNode) {
            allKeys.addAll(extractIssueKeys(commit.path("message").asText("")));
        }
        List<IssueEntity> projectIssues = findProjectScopedIssues(binding, allKeys);
        if (projectIssues.isEmpty()) {
            return 0;
        }

        Map<String, IssueEntity> issueByKey = new HashMap<>();
        for (IssueEntity issue : projectIssues) {
            issueByKey.put(issue.getIssueKey(), issue);
        }

        Set<Long> linkedIssueIds = new LinkedHashSet<>();
        for (JsonNode commit : commitsNode) {
            String sha = commit.path("id").asText("");
            String msg = commit.path("message").asText("");
            String url = commit.path("url")
                    .asText("https://github.com/" + binding.getRepoFullName() + "/commit/" + sha);
            String author = commit.path("author").path("name").asText("unknown");
            Instant committedAt = parseInstantOrNow(commit.path("timestamp").asText(null));

            Set<String> commitKeys = extractIssueKeys(msg, branchName);
            for (String key : commitKeys) {
                IssueEntity issue = issueByKey.get(key);
                if (issue != null && !sha.isBlank()
                        && !commitLinkRepository.existsByRepoBindingIdAndIssueIdAndCommitSha(
                                binding.getId(), issue.getId(), sha)) {
                    String safeMsg = msg.length() > 480 ? msg.substring(0, 480) : msg;
                    commitLinkRepository.save(GithubCommitLinkEntity.builder()
                            .workspaceId(binding.getWorkspaceId())
                            .repoBindingId(binding.getId())
                            .issueId(issue.getId())
                            .commitSha(sha)
                            .message(safeMsg)
                            .authorName(author)
                            .htmlUrl(url)
                            .committedAt(committedAt)
                            .build());
                    linkedIssueIds.add(issue.getId());
                }
            }
        }
        return linkedIssueIds.size();
    }

    private int handleCreateEvent(GithubRepoBindingEntity binding, JsonNode root) {
        String refType = root.path("ref_type").asText("");
        String branchName = root.path("ref").asText("");
        if (!"branch".equals(refType) || branchName.isBlank()) {
            return 0;
        }
        Set<String> keys = extractIssueKeys(branchName);
        List<IssueEntity> matched = findProjectScopedIssues(binding, keys);
        for (IssueEntity issue : matched) {
            if (!branchLinkRepository.existsByRepoBindingIdAndBranchName(binding.getId(), branchName)) {
                branchLinkRepository.save(GithubBranchLinkEntity.builder()
                        .workspaceId(binding.getWorkspaceId())
                        .repoBindingId(binding.getId())
                        .issueId(issue.getId())
                        .branchName(branchName)
                        .htmlUrl("https://github.com/" + binding.getRepoFullName() + "/tree/" + branchName)
                        .build());
            }
        }
        if (binding.isAutoTransition() && binding.getInProgressStatusId() != null && !matched.isEmpty()) {
            applyAutoTransitionBatch(binding, matched, binding.getInProgressStatusId(), "브랜치 생성 (" + branchName + ")");
        }
        return matched.size();
    }

    private int handleCheckSuiteEvent(GithubRepoBindingEntity binding, JsonNode root) {
        JsonNode suite = root.path("check_suite");
        String conclusion = suite.path("conclusion").asText("");
        String status = conclusion.isBlank()
                ? suite.path("status").asText("UNKNOWN").toUpperCase(Locale.ROOT)
                : conclusion.toUpperCase(Locale.ROOT);
        JsonNode prs = suite.path("pull_requests");
        if (!prs.isArray()) {
            return 0;
        }
        int updated = 0;
        for (JsonNode prRef : prs) {
            int prNum = prRef.path("number").asInt(0);
            if (prNum > 0) {
                pullRequestRepository.findByRepoBindingIdAndPrNumber(binding.getId(), prNum)
                        .ifPresent(pr -> pr.updateCheckStatus(status));
                updated++;
            }
        }
        return updated;
    }

    private int handlePrCommentEvent(
            GithubRepoBindingEntity binding,
            GithubIntegrationEntity integration,
            JsonNode root,
            boolean reviewComment
    ) {
        String action = root.path("action").asText("");
        if (!"created".equals(action)) {
            return 0;
        }

        int prNumber;
        if (reviewComment) {
            prNumber = root.path("pull_request").path("number").asInt(0);
        } else {
            JsonNode issueNode = root.path("issue");
            if (!issueNode.hasNonNull("pull_request")) {
                return 0;
            }
            prNumber = issueNode.path("number").asInt(0);
        }

        JsonNode commentNode = root.path("comment");
        long externalCommentId = commentNode.path("id").asLong(0L);
        String body = commentNode.path("body").asText("").trim();
        String authorLogin = commentNode.path("user").path("login").asText("github-user");

        if (prNumber <= 0 || externalCommentId <= 0L || body.isBlank()) {
            return 0;
        }
        if (NEXUS_COMMENT_MARKER_PATTERN.matcher(body).find()) {
            log.info("Ignored echoed NexusWork comment from GitHub webhook: prNumber={}, externalCommentId={}",
                    prNumber, externalCommentId);
            return 0;
        }
        if (commentRepository.existsByExternalSourceAndExternalCommentId(EXTERNAL_SOURCE_GITHUB, externalCommentId)) {
            log.info("Ignored duplicate GitHub PR comment: externalCommentId={}", externalCommentId);
            return 0;
        }

        GithubPullRequestEntity pr = pullRequestRepository
                .findByRepoBindingIdAndPrNumber(binding.getId(), prNumber)
                .orElse(null);
        if (pr == null) {
            return 0;
        }

        List<GithubPrIssueLinkEntity> prLinks = prIssueLinkRepository.findByIdPrId(pr.getId());
        if (prLinks.isEmpty()) {
            return 0;
        }

        List<Long> linkedIssueIds = prLinks.stream()
                .map(link -> link.getId().getIssueId())
                .toList();
        List<IssueEntity> matchedIssues = issueRepository.findAllById(linkedIssueIds).stream()
                .filter(issue -> issue.getWorkspaceId().equals(binding.getWorkspaceId())
                        && issue.getProjectId().equals(binding.getProjectId()))
                .toList();
        if (matchedIssues.isEmpty()) {
            return 0;
        }

        String displayExternalAuthor = authorLogin + " (GitHub)";
        int syncedCount = 0;
        for (int index = 0; index < matchedIssues.size(); index++) {
            IssueEntity issue = matchedIssues.get(index);
            IssueCommentEntity savedComment = commentRepository.save(IssueCommentEntity.builder()
                    .issueId(issue.getId())
                    .authorId(integration.getCreatedBy())
                    .body(body)
                    .externalSource(EXTERNAL_SOURCE_GITHUB)
                    .externalCommentId(index == 0 ? externalCommentId : null)
                    .externalAuthorName(displayExternalAuthor)
                    .build());

            String singleLine = body.replace('\r', ' ').replace('\n', ' ').trim();
            String preview = singleLine.length() > 80 ? singleLine.substring(0, 77) + "..." : singleLine;
            Long savedCommentId = savedComment != null ? savedComment.getId() : null;
            eventPublisher.publishEvent(new IssueActivityEvent(
                    binding.getWorkspaceId(),
                    issue.getProjectId(),
                    issue.getId(),
                    issue.getIssueKey(),
                    issue.getTitle(),
                    "GITHUB_PR_COMMENT",
                    "PR #" + prNumber + " 코멘트 (" + authorLogin + "): " + preview,
                    BOT_ACTOR_ID,
                    displayExternalAuthor
            ));
            eventPublisher.publishEvent(new IssueCommentCreatedEvent(
                    binding.getWorkspaceId(),
                    issue.getProjectId(),
                    issue.getId(),
                    issue.getIssueKey(),
                    issue.getTitle(),
                    savedCommentId,
                    null,
                    BOT_ACTOR_ID,
                    displayExternalAuthor,
                    body,
                    false,
                    Set.of()
            ));
            syncedCount++;
        }
        return syncedCount;
    }

    private List<IssueEntity> findProjectScopedIssues(GithubRepoBindingEntity binding, Set<String> keys) {
        if (keys.isEmpty()) {
            return List.of();
        }
        return issueRepository.findByWorkspaceIdAndIssueKeyIn(binding.getWorkspaceId(), keys)
                .stream()
                .filter(i -> i.getProjectId().equals(binding.getProjectId()))
                .toList();
    }

    private Long resolveTargetStatusForPrAction(
            GithubRepoBindingEntity binding,
            String action,
            boolean draft,
            boolean merged
    ) {
        if ("closed".equals(action) && merged) {
            return binding.getDoneStatusId();
        }
        if ("review_requested".equals(action) || "ready_for_review".equals(action)) {
            return binding.getReviewStatusId();
        }
        if (("opened".equals(action) || "reopened".equals(action)) && !draft) {
            return binding.getInProgressStatusId();
        }
        return null;
    }

    private void applyAutoTransitionBatch(
            GithubRepoBindingEntity binding,
            List<IssueEntity> issues,
            Long targetStatusId,
            String triggerDetail
    ) {
        List<WorkflowStatusEntity> projectStatuses = statusRepository
                .findByProjectIdOrderBySortOrderAscIdAsc(binding.getProjectId());
        Map<Long, WorkflowStatusEntity> statusMap = new HashMap<>();
        for (WorkflowStatusEntity status : projectStatuses) {
            statusMap.put(status.getId(), status);
        }

        WorkflowStatusEntity targetStatus = statusMap.get(targetStatusId);
        if (targetStatus == null) {
            return;
        }

        for (IssueEntity issue : issues) {
            Long currentStatusId = issue.getStatusId();
            if (currentStatusId.equals(targetStatusId)) {
                continue;
            }
            WorkflowStatusEntity currentStatus = statusMap.get(currentStatusId);
            // Regression guard: never move an already DONE issue backward via webhook automation.
            if (currentStatus != null
                    && currentStatus.getCategory() == StatusCategory.DONE
                    && targetStatus.getCategory() != StatusCategory.DONE) {
                continue;
            }
            boolean allowed = transitionRepository.existsByProjectIdAndFromStatusIdAndToStatusId(
                    binding.getProjectId(), currentStatusId, targetStatusId
            );
            if (!allowed) {
                continue;
            }
            issue.move(targetStatusId, issue.getSprintId(), issue.getRankKey());
            eventPublisher.publishEvent(new IssueActivityEvent(
                    binding.getWorkspaceId(),
                    binding.getProjectId(),
                    issue.getId(),
                    issue.getIssueKey(),
                    issue.getTitle(),
                    "GITHUB_AUTO_TRANSITION",
                    triggerDetail + " → " + targetStatus.getName(),
                    BOT_ACTOR_ID,
                    BOT_ACTOR_NAME
            ));
        }
    }

    private Map<String, Object> buildPrPayload(
            String action,
            int prNum,
            String title,
            String state,
            boolean draft,
            boolean merged,
            String headBranch,
            String baseBranch,
            String author,
            String repoFullName,
            String issueKey
    ) {
        return Map.of(
                "action", action,
                "number", prNum,
                "pull_request", Map.of(
                        "number", prNum,
                        "title", title,
                        "body", "Closes " + issueKey,
                        "state", state,
                        "draft", draft,
                        "merged", merged,
                        "html_url", "https://github.com/" + repoFullName + "/pull/" + prNum,
                        "head", Map.of("ref", headBranch),
                        "base", Map.of("ref", baseBranch),
                        "user", Map.of("login", author)
                )
        );
    }

    private String computeHmacHeader(String secret, byte[] payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(payload);
            return "sha256=" + HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "HMAC 서명 계산에 실패했습니다.");
        }
    }

    private JsonNode parseJson(byte[] rawPayload) {
        try {
            return objectMapper.readTree(rawPayload);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "유효하지 않은 GitHub Webhook JSON 페이로드입니다.");
        }
    }

    private Instant parseInstantOrNow(String raw) {
        if (raw == null || raw.isBlank()) {
            return Instant.now();
        }
        try {
            return Instant.parse(raw);
        } catch (Exception ex) {
            return Instant.now();
        }
    }
}
