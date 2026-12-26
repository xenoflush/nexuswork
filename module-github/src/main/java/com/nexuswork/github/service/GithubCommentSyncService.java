package com.nexuswork.github.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AesGcmCryptoService;
import com.nexuswork.github.client.GithubClientPort;
import com.nexuswork.github.domain.GithubIntegrationEntity;
import com.nexuswork.github.domain.GithubRepoBindingEntity;
import com.nexuswork.github.domain.GithubSyncOutboxEntity;
import com.nexuswork.github.dto.GithubDtos.PullRequestResponse;
import com.nexuswork.github.mapper.GithubQueryMapper;
import com.nexuswork.github.repository.GithubIntegrationRepository;
import com.nexuswork.github.repository.GithubRepoBindingRepository;
import com.nexuswork.github.repository.GithubSyncOutboxRepository;
import com.nexuswork.tracker.repository.IssueCommentRepository;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈 댓글 작성 시 사용자가 선택한 경우 연결된 GitHub 오픈 PR로 코멘트를 단방향 전파하고 에코 마커로 순환 동기화를 차단한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GithubCommentSyncService {

    private static final String EXTERNAL_SOURCE_GITHUB = "GITHUB";
    private static final String NEXUS_COMMENT_MARKER_PREFIX = "<!-- nexus-comment-id:";
    private static final String NEXUS_COMMENT_MARKER_SUFFIX = " -->";

    private final GithubQueryMapper githubQueryMapper;
    private final GithubRepoBindingRepository bindingRepository;
    private final GithubIntegrationRepository integrationRepository;
    private final GithubSyncOutboxRepository outboxRepository;
    private final IssueCommentRepository commentRepository;
    private final GithubClientPort githubClientPort;
    private final AesGcmCryptoService cryptoService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 댓글 커밋 완료 후 GitHub PR 공유 옵트인 이벤트를 처리하여 외부 코멘트를 게시하고 외부 ID를 매핑한다.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onIssueCommentCreated(IssueCommentCreatedEvent event) {
        if (!event.shareToGithub()) {
            return;
        }
        if (event.body() != null && event.body().contains(NEXUS_COMMENT_MARKER_PREFIX)) {
            return;
        }

        List<PullRequestResponse> openPrs = githubQueryMapper.selectPullRequestsByIssueId(event.issueId())
                .stream()
                .filter(pr -> "OPEN".equalsIgnoreCase(pr.state()))
                .toList();
        if (openPrs.isEmpty()) {
            log.info("Skipped GitHub outbound comment sync because no OPEN linked PR exists: issueId={}, commentId={}",
                    event.issueId(), event.commentId());
            return;
        }

        String replyTag = event.parentCommentId() != null ? " (대댓글)" : "";
        String outboundBody = "[" + event.issueKey() + "] " + event.authorName() + replyTag + "\n"
                + event.body() + "\n\n"
                + NEXUS_COMMENT_MARKER_PREFIX + event.commentId() + NEXUS_COMMENT_MARKER_SUFFIX;

        boolean externalLinked = false;
        for (PullRequestResponse pr : openPrs) {
            GithubRepoBindingEntity binding = bindingRepository.findById(pr.repoBindingId()).orElse(null);
            if (binding == null) {
                continue;
            }
            GithubIntegrationEntity integration = integrationRepository.findById(binding.getIntegrationId())
                    .orElse(null);
            if (integration == null) {
                continue;
            }

            try {
                String token = cryptoService.decrypt(integration.getAccessTokenEnc());
                Long githubCommentId = githubClientPort.postPullRequestComment(
                        token, pr.repoFullName(), pr.prNumber(), outboundBody
                );
                if (githubCommentId != null && !externalLinked) {
                    linkExternalCommentId(event.commentId(), githubCommentId);
                    externalLinked = true;
                }
                log.info("Synced issue comment to GitHub PR: issueKey={}, commentId={}, prNumber={}, externalCommentId={}",
                        event.issueKey(), event.commentId(), pr.prNumber(), githubCommentId);
            } catch (RuntimeException ex) {
                log.warn("Failed to sync issue comment to GitHub PR; enqueueing outbox retry: issueKey={}, commentId={}, prNumber={}, reason={}",
                        event.issueKey(), event.commentId(), pr.prNumber(), ex.getMessage());
                enqueueOutboxRetry(event, binding.getId(), pr, outboundBody, ex.getMessage());
            }
        }
    }

    private void enqueueOutboxRetry(
            IssueCommentCreatedEvent event,
            Long repoBindingId,
            PullRequestResponse pr,
            String outboundBody,
            String errorMessage
    ) {
        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(Map.of(
                    "commentId", event.commentId(),
                    "issueKey", event.issueKey(),
                    "repoFullName", pr.repoFullName(),
                    "prNumber", pr.prNumber(),
                    "body", outboundBody
            ));
        } catch (JsonProcessingException jsonEx) {
            log.error("Failed to serialize GitHub outbox payload: commentId={}", event.commentId(), jsonEx);
            return;
        }

        transactionTemplate.executeWithoutResult(status -> {
            GithubSyncOutboxEntity outbox = GithubSyncOutboxEntity.builder()
                    .workspaceId(event.workspaceId())
                    .repoBindingId(repoBindingId)
                    .issueId(event.issueId())
                    .eventType("PR_COMMENT")
                    .payloadJson(payloadJson)
                    .build();
            outbox.markFailed(errorMessage, 3);
            outboxRepository.save(outbox);
        });
    }

    private void linkExternalCommentId(Long commentId, Long githubCommentId) {
        transactionTemplate.executeWithoutResult(status ->
                commentRepository.findById(commentId)
                        .ifPresent(comment -> comment.linkExternal(EXTERNAL_SOURCE_GITHUB, githubCommentId))
        );
    }
}
