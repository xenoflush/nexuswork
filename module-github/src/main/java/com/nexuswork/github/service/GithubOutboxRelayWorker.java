package com.nexuswork.github.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexuswork.common.security.AesGcmCryptoService;
import com.nexuswork.github.client.GithubClientPort;
import com.nexuswork.github.domain.GithubIntegrationEntity;
import com.nexuswork.github.domain.GithubRepoBindingEntity;
import com.nexuswork.github.domain.GithubSyncOutboxEntity;
import com.nexuswork.github.repository.GithubIntegrationRepository;
import com.nexuswork.github.repository.GithubRepoBindingRepository;
import com.nexuswork.github.repository.GithubSyncOutboxRepository;
import com.nexuswork.tracker.repository.IssueCommentRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Date: 2026-12-26
 * Author: JaeHwan
 * Purpose: GitHub 아웃바운드 코멘트 전송 실패 건(github_sync_outbox)을 DB 트랜잭션 밖에서 최대 3회까지 재시도한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GithubOutboxRelayWorker {

    private static final String STATUS_PENDING = "PENDING";
    private static final String EVENT_PR_COMMENT = "PR_COMMENT";
    private static final String EXTERNAL_SOURCE_GITHUB = "GITHUB";
    private static final int MAX_RETRIES = 3;

    private final GithubSyncOutboxRepository outboxRepository;
    private final GithubRepoBindingRepository bindingRepository;
    private final GithubIntegrationRepository integrationRepository;
    private final IssueCommentRepository commentRepository;
    private final GithubClientPort githubClientPort;
    private final AesGcmCryptoService cryptoService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: PENDING 상태 아웃박스 항목을 순차 조회해 외부 API 호출 후 성공/실패 상태를 갱신한다.
     */
    @Scheduled(fixedDelay = 30_000L)
    public void relayPendingOutbox() {
        List<GithubSyncOutboxEntity> pending = outboxRepository.findTop20ByStatusOrderByIdAsc(STATUS_PENDING);
        for (GithubSyncOutboxEntity item : pending) {
            processSingleItem(item);
        }
    }

    private void processSingleItem(GithubSyncOutboxEntity item) {
        if (!EVENT_PR_COMMENT.equals(item.getEventType())) {
            markFailed(item.getId(), "Unsupported outbox eventType: " + item.getEventType());
            return;
        }

        GithubRepoBindingEntity binding = bindingRepository.findById(item.getRepoBindingId()).orElse(null);
        if (binding == null) {
            markFailed(item.getId(), "Repository binding not found");
            return;
        }
        GithubIntegrationEntity integration = integrationRepository.findById(binding.getIntegrationId()).orElse(null);
        if (integration == null) {
            markFailed(item.getId(), "GitHub integration not found");
            return;
        }

        try {
            JsonNode payload = objectMapper.readTree(item.getPayloadJson());
            long commentId = payload.path("commentId").asLong(0L);
            int prNumber = payload.path("prNumber").asInt(0);
            String repoFullName = payload.path("repoFullName").asText("");
            String body = payload.path("body").asText("");

            String token = cryptoService.decrypt(integration.getAccessTokenEnc());
            Long externalCommentId = githubClientPort.postPullRequestComment(token, repoFullName, prNumber, body);
            markSentAndLink(item.getId(), commentId, externalCommentId);
            log.info("Relayed GitHub outbox comment: outboxId={}, prNumber={}, externalCommentId={}",
                    item.getId(), prNumber, externalCommentId);
        } catch (Exception ex) {
            log.warn("GitHub outbox relay failed: outboxId={}, retryCount={}, reason={}",
                    item.getId(), item.getRetryCount(), ex.getMessage());
            markFailed(item.getId(), ex.getMessage());
        }
    }

    private void markSentAndLink(Long outboxId, long commentId, Long externalCommentId) {
        transactionTemplate.executeWithoutResult(status -> {
            outboxRepository.findById(outboxId).ifPresent(GithubSyncOutboxEntity::markSent);
            if (commentId > 0L && externalCommentId != null) {
                commentRepository.findById(commentId)
                        .filter(comment -> comment.getExternalCommentId() == null)
                        .ifPresent(comment -> comment.linkExternal(EXTERNAL_SOURCE_GITHUB, externalCommentId));
            }
        });
    }

    private void markFailed(Long outboxId, String reason) {
        transactionTemplate.executeWithoutResult(status ->
                outboxRepository.findById(outboxId)
                        .ifPresent(entity -> entity.markFailed(reason, MAX_RETRIES))
        );
    }
}
