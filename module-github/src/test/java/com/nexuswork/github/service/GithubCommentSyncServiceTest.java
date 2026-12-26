package com.nexuswork.github.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.nexuswork.tracker.domain.IssueCommentEntity;
import com.nexuswork.tracker.repository.IssueCommentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈 댓글 옵트인 GitHub PR 전파, 오픈 PR 필터링 및 에코 마커 기반 외부 ID 매핑을 단위 테스트한다.
 */
@ExtendWith(MockitoExtension.class)
class GithubCommentSyncServiceTest {

    @Mock
    private GithubQueryMapper githubQueryMapper;
    @Mock
    private GithubRepoBindingRepository bindingRepository;
    @Mock
    private GithubIntegrationRepository integrationRepository;
    @Mock
    private GithubSyncOutboxRepository outboxRepository;
    @Mock
    private IssueCommentRepository commentRepository;
    @Mock
    private GithubClientPort githubClientPort;
    @Mock
    private TransactionTemplate transactionTemplate;

    private AesGcmCryptoService cryptoService;
    private GithubCommentSyncService commentSyncService;

    @BeforeEach
    void setUp() {
        cryptoService = new AesGcmCryptoService("unit-test-master-key-for-aes-256-gcm");
        commentSyncService = new GithubCommentSyncService(
                githubQueryMapper,
                bindingRepository,
                integrationRepository,
                outboxRepository,
                commentRepository,
                githubClientPort,
                cryptoService,
                transactionTemplate,
                new ObjectMapper()
        );
        lenient().doAnswer(inv -> {
            Consumer<TransactionStatus> callback = inv.getArgument(0);
            callback.accept(null);
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    @Test
    void onIssueCommentCreated_skipsWhenShareToGithubIsFalse() {
        IssueCommentCreatedEvent event = new IssueCommentCreatedEvent(
                1L, 100L, 500L, "NEXUS-1", "테스트 이슈",
                700L, null, 10L, "Alice", "내부 코멘트입니다.", false, Set.of()
        );

        commentSyncService.onIssueCommentCreated(event);

        verify(githubClientPort, never()).postPullRequestComment(any(), any(), anyInt(), any());
    }

    @Test
    void onIssueCommentCreated_postsOnlyToOpenPrWithMarkerAndLinksExternalId() {
        PullRequestResponse openPr = new PullRequestResponse(
                11L, 50L, "nexus-eng/core", 77, "[NEXUS-1] Open PR",
                "OPEN", false, false, "feature/NEXUS-1", "main", "alice",
                "https://github.com/nexus-eng/core/pull/77", "SUCCESS", Instant.now()
        );
        PullRequestResponse closedPr = new PullRequestResponse(
                12L, 50L, "nexus-eng/core", 55, "[NEXUS-1] Old Closed PR",
                "CLOSED", false, true, "feature/NEXUS-1-old", "main", "alice",
                "https://github.com/nexus-eng/core/pull/55", "SUCCESS", Instant.now()
        );
        GithubIntegrationEntity integration = GithubIntegrationEntity.builder()
                .workspaceId(1L)
                .name("MainGitHub")
                .githubOwner("nexus-eng")
                .accessTokenEnc(cryptoService.encrypt("ghp_plain_token"))
                .tokenMasked("****oken")
                .webhookSecretEnc(cryptoService.encrypt("secret-12345"))
                .secretMasked("****2345")
                .createdBy(10L)
                .build();
        ReflectionTestUtils.setField(integration, "id", 10L);

        GithubRepoBindingEntity binding = GithubRepoBindingEntity.builder()
                .workspaceId(1L).integrationId(10L).projectId(100L)
                .repoFullName("nexus-eng/core").defaultBranch("main")
                .autoTransition(true).build();
        ReflectionTestUtils.setField(binding, "id", 50L);

        IssueCommentEntity savedEntity = IssueCommentEntity.builder()
                .issueId(500L).parentCommentId(699L).authorId(10L).body("리뷰 확인했습니다.").build();
        ReflectionTestUtils.setField(savedEntity, "id", 700L);

        when(githubQueryMapper.selectPullRequestsByIssueId(500L)).thenReturn(List.of(closedPr, openPr));
        when(bindingRepository.findById(50L)).thenReturn(Optional.of(binding));
        when(integrationRepository.findById(10L)).thenReturn(Optional.of(integration));
        when(githubClientPort.postPullRequestComment(eq("ghp_plain_token"), eq("nexus-eng/core"), eq(77), any()))
                .thenReturn(99100L);
        when(commentRepository.findById(700L)).thenReturn(Optional.of(savedEntity));

        IssueCommentCreatedEvent event = new IssueCommentCreatedEvent(
                1L, 100L, 500L, "NEXUS-1", "테스트 이슈",
                700L, 699L, 10L, "Alice", "리뷰 확인했습니다.", true, Set.of()
        );

        commentSyncService.onIssueCommentCreated(event);

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(githubClientPort).postPullRequestComment(
                eq("ghp_plain_token"), eq("nexus-eng/core"), eq(77), bodyCaptor.capture()
        );
        verify(githubClientPort, never()).postPullRequestComment(any(), any(), eq(55), any());
        assertThat(bodyCaptor.getValue()).contains("[NEXUS-1] Alice (대댓글)");
        assertThat(bodyCaptor.getValue()).contains("<!-- nexus-comment-id:700 -->");
        assertThat(savedEntity.getExternalSource()).isEqualTo("GITHUB");
        assertThat(savedEntity.getExternalCommentId()).isEqualTo(99100L);
    }

    @Test
    void onIssueCommentCreated_enqueuesOutboxRetryWhenGithubCallFails() {
        PullRequestResponse openPr = new PullRequestResponse(
                11L, 50L, "nexus-eng/core", 77, "[NEXUS-1] Open PR",
                "OPEN", false, false, "feature/NEXUS-1", "main", "alice",
                "https://github.com/nexus-eng/core/pull/77", "SUCCESS", Instant.now()
        );
        GithubIntegrationEntity integration = GithubIntegrationEntity.builder()
                .workspaceId(1L).name("MainGitHub").githubOwner("nexus-eng")
                .accessTokenEnc(cryptoService.encrypt("ghp_plain_token")).tokenMasked("****oken")
                .webhookSecretEnc(cryptoService.encrypt("secret-12345")).secretMasked("****2345")
                .createdBy(10L).build();
        ReflectionTestUtils.setField(integration, "id", 10L);

        GithubRepoBindingEntity binding = GithubRepoBindingEntity.builder()
                .workspaceId(1L).integrationId(10L).projectId(100L)
                .repoFullName("nexus-eng/core").defaultBranch("main").autoTransition(true).build();
        ReflectionTestUtils.setField(binding, "id", 50L);

        when(githubQueryMapper.selectPullRequestsByIssueId(500L)).thenReturn(List.of(openPr));
        when(bindingRepository.findById(50L)).thenReturn(Optional.of(binding));
        when(integrationRepository.findById(10L)).thenReturn(Optional.of(integration));
        when(githubClientPort.postPullRequestComment(any(), any(), eq(77), any()))
                .thenThrow(new RuntimeException("GitHub 502 timeout"));

        IssueCommentCreatedEvent event = new IssueCommentCreatedEvent(
                1L, 100L, 500L, "NEXUS-1", "테스트 이슈",
                700L, null, 10L, "Alice", "재시도 테스트", true, Set.of()
        );

        commentSyncService.onIssueCommentCreated(event);

        ArgumentCaptor<GithubSyncOutboxEntity> outboxCaptor = ArgumentCaptor.forClass(GithubSyncOutboxEntity.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        GithubSyncOutboxEntity saved = outboxCaptor.getValue();
        assertThat(saved.getEventType()).isEqualTo("PR_COMMENT");
        assertThat(saved.getStatus()).isEqualTo("PENDING");
        assertThat(saved.getRetryCount()).isEqualTo(1);
    }
}
