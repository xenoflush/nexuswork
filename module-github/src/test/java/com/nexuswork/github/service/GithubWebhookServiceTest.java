package com.nexuswork.github.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AesGcmCryptoService;
import com.nexuswork.github.domain.GithubIntegrationEntity;
import com.nexuswork.github.domain.GithubPrIssueLinkEntity;
import com.nexuswork.github.domain.GithubPullRequestEntity;
import com.nexuswork.github.domain.GithubRepoBindingEntity;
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
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import com.nexuswork.tracker.repository.IssueCommentRepository;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.WorkflowStatusRepository;
import com.nexuswork.tracker.repository.WorkflowTransitionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub Webhook HMAC 서명 검증, Delivery ID 멱등성, 프로젝트 격리 매칭 및 완료 이슈 역행 방지 규칙을 단위 테스트한다.
 */
@ExtendWith(MockitoExtension.class)
class GithubWebhookServiceTest {

    private static final String RAW_SECRET = "my-webhook-secret-key";

    @Mock
    private GithubRepoBindingRepository bindingRepository;
    @Mock
    private GithubIntegrationRepository integrationRepository;
    @Mock
    private GithubPullRequestRepository pullRequestRepository;
    @Mock
    private GithubPrIssueLinkRepository prIssueLinkRepository;
    @Mock
    private GithubCommitLinkRepository commitLinkRepository;
    @Mock
    private GithubBranchLinkRepository branchLinkRepository;
    @Mock
    private GithubWebhookDeliveryRepository deliveryRepository;
    @Mock
    private IssueRepository issueRepository;
    @Mock
    private IssueCommentRepository commentRepository;
    @Mock
    private WorkflowStatusRepository statusRepository;
    @Mock
    private WorkflowTransitionRepository transitionRepository;
    @Mock
    private AccessControlPort accessControlPort;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AesGcmCryptoService cryptoService;
    private GithubWebhookService webhookService;
    private GithubRepoBindingEntity binding;
    private GithubIntegrationEntity integration;

    @BeforeEach
    void setUp() {
        cryptoService = new AesGcmCryptoService("unit-test-master-key-for-aes-256-gcm");
        webhookService = new GithubWebhookService(
                bindingRepository,
                integrationRepository,
                pullRequestRepository,
                prIssueLinkRepository,
                commitLinkRepository,
                branchLinkRepository,
                deliveryRepository,
                issueRepository,
                commentRepository,
                statusRepository,
                transitionRepository,
                cryptoService,
                accessControlPort,
                new ObjectMapper(),
                eventPublisher
        );

        integration = GithubIntegrationEntity.builder()
                .workspaceId(1L)
                .name("TestOrg")
                .githubOwner("nexus-eng")
                .accessTokenEnc(cryptoService.encrypt("ghp_1234567890"))
                .tokenMasked("****7890")
                .webhookSecretEnc(cryptoService.encrypt(RAW_SECRET))
                .secretMasked("****-key")
                .createdBy(1L)
                .build();
        ReflectionTestUtils.setField(integration, "id", 10L);

        binding = GithubRepoBindingEntity.builder()
                .workspaceId(1L)
                .integrationId(10L)
                .projectId(100L)
                .repoFullName("nexus-eng/core")
                .defaultBranch("main")
                .autoTransition(true)
                .inProgressStatusId(2L)
                .reviewStatusId(3L)
                .doneStatusId(4L)
                .build();
        ReflectionTestUtils.setField(binding, "id", 50L);
    }

    @Test
    void verifyAndProcess_rejectsInvalidSignature() {
        byte[] payload = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);
        when(bindingRepository.findById(50L)).thenReturn(Optional.of(binding));
        when(integrationRepository.findById(10L)).thenReturn(Optional.of(integration));

        assertThatThrownBy(() -> webhookService.verifyAndProcess(
                50L, "deliv-1", "pull_request", "sha256=deadbeef", payload
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GITHUB_SIGNATURE_INVALID);

        verify(deliveryRepository, never()).saveAndFlush(any());
    }

    @Test
    void verifyAndProcess_ignoresDuplicateDeliveryId() throws Exception {
        byte[] payload = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);
        String sig = sign(RAW_SECRET, payload);

        when(bindingRepository.findById(50L)).thenReturn(Optional.of(binding));
        when(integrationRepository.findById(10L)).thenReturn(Optional.of(integration));
        when(deliveryRepository.existsById("dup-uuid")).thenReturn(true);

        WebhookProcessResult result = webhookService.verifyAndProcess(
                50L, "dup-uuid", "pull_request", sig, payload
        );

        assertThat(result.duplicate()).isTrue();
        verify(pullRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    void verifyAndProcess_linksBoundProjectOnlyAndGuardsDoneIssueAgainstRegression() throws Exception {
        String json = """
                {
                  "action": "opened",
                  "number": 77,
                  "pull_request": {
                    "number": 77,
                    "title": "[NEXUS-1] [OTHER-9] 결제 기능 PR",
                    "body": "Refs NEXUS-1 and OTHER-9",
                    "state": "open",
                    "draft": false,
                    "merged": false,
                    "html_url": "https://github.com/nexus-eng/core/pull/77",
                    "head": {"ref": "feature/NEXUS-1-pay"},
                    "base": {"ref": "main"},
                    "user": {"login": "bob"}
                  }
                }
                """;
        byte[] payload = json.getBytes(StandardCharsets.UTF_8);
        String sig = sign(RAW_SECRET, payload);

        IssueEntity doneIssueInBoundProject = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.STORY).priority(IssuePriority.HIGH)
                .statusId(4L).title("이미 완료된 이슈").reporterId(1L).rankKey("n").build();
        ReflectionTestUtils.setField(doneIssueInBoundProject, "id", 1001L);

        IssueEntity otherProjectIssue = IssueEntity.builder()
                .workspaceId(1L).projectId(999L).issueKey("OTHER-9").issueSeq(9L)
                .issueType(IssueType.TASK).priority(IssuePriority.LOW)
                .statusId(1L).title("타 프로젝트 이슈").reporterId(1L).rankKey("n").build();
        ReflectionTestUtils.setField(otherProjectIssue, "id", 2002L);

        WorkflowStatusEntity inProgStatus = WorkflowStatusEntity.builder()
                .projectId(100L).name("진행 중").category(StatusCategory.IN_PROGRESS).sortOrder(2).color("#2563EB").build();
        ReflectionTestUtils.setField(inProgStatus, "id", 2L);

        WorkflowStatusEntity doneStatus = WorkflowStatusEntity.builder()
                .projectId(100L).name("완료").category(StatusCategory.DONE).sortOrder(4).color("#059669").build();
        ReflectionTestUtils.setField(doneStatus, "id", 4L);

        when(bindingRepository.findById(50L)).thenReturn(Optional.of(binding));
        when(integrationRepository.findById(10L)).thenReturn(Optional.of(integration));
        when(deliveryRepository.existsById("deliv-77")).thenReturn(false);
        when(pullRequestRepository.findByRepoBindingIdAndPrNumber(50L, 77)).thenReturn(Optional.empty());
        when(pullRequestRepository.saveAndFlush(any(GithubPullRequestEntity.class))).thenAnswer(inv -> {
            GithubPullRequestEntity saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 555L);
            return saved;
        });
        when(issueRepository.findByWorkspaceIdAndIssueKeyIn(anyLong(), any()))
                .thenReturn(List.of(doneIssueInBoundProject, otherProjectIssue));
        when(statusRepository.findByProjectIdOrderBySortOrderAscIdAsc(100L))
                .thenReturn(List.of(inProgStatus, doneStatus));

        WebhookProcessResult result = webhookService.verifyAndProcess(
                50L, "deliv-77", "pull_request", sig, payload
        );

        assertThat(result.linkedIssueCount()).isEqualTo(1);
        // Must remain DONE (statusId == 4L), not regressed back to IN_PROGRESS (2L)
        assertThat(doneIssueInBoundProject.getStatusId()).isEqualTo(4L);
    }

    @Test
    void verifyAndProcess_syncsInboundPrCommentToLinkedIssueWithoutOutboundLoop() throws Exception {
        String json = """
                {
                  "action": "created",
                  "issue": {
                    "number": 77,
                    "pull_request": {
                      "url": "https://api.github.com/repos/nexus-eng/core/pulls/77"
                    }
                  },
                  "comment": {
                    "id": 8888,
                    "body": "PR 코드 리뷰 반영 완료했습니다.",
                    "user": {"login": "reviewer-kim"}
                  }
                }
                """;
        byte[] payload = json.getBytes(StandardCharsets.UTF_8);
        String sig = sign(RAW_SECRET, payload);

        GithubPullRequestEntity pr = GithubPullRequestEntity.builder()
                .workspaceId(1L).repoBindingId(50L).prNumber(77).title("PR").state("OPEN")
                .draft(false).merged(false).headBranch("feature/NEXUS-1").baseBranch("main")
                .authorLogin("bob").htmlUrl("https://github.com/nexus-eng/core/pull/77")
                .checkStatus("UNKNOWN").build();
        ReflectionTestUtils.setField(pr, "id", 555L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM)
                .statusId(2L).title("테스트 이슈").reporterId(1L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 1001L);

        when(bindingRepository.findById(50L)).thenReturn(Optional.of(binding));
        when(integrationRepository.findById(10L)).thenReturn(Optional.of(integration));
        when(deliveryRepository.existsById("deliv-cmt-1")).thenReturn(false);
        when(commentRepository.existsByExternalSourceAndExternalCommentId("GITHUB", 8888L)).thenReturn(false);
        when(pullRequestRepository.findByRepoBindingIdAndPrNumber(50L, 77)).thenReturn(Optional.of(pr));
        when(prIssueLinkRepository.findByIdPrId(555L)).thenReturn(List.of(new GithubPrIssueLinkEntity(555L, 1001L)));
        when(issueRepository.findAllById(List.of(1001L))).thenReturn(List.of(issue));
        when(commentRepository.save(any(IssueCommentEntity.class))).thenAnswer(inv -> {
            IssueCommentEntity entity = inv.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 901L);
            return entity;
        });

        WebhookProcessResult result = webhookService.verifyAndProcess(
                50L, "deliv-cmt-1", "issue_comment", sig, payload
        );

        assertThat(result.linkedIssueCount()).isEqualTo(1);
        ArgumentCaptor<IssueCommentEntity> commentCaptor = ArgumentCaptor.forClass(IssueCommentEntity.class);
        verify(commentRepository).save(commentCaptor.capture());
        IssueCommentEntity saved = commentCaptor.getValue();
        assertThat(saved.getIssueId()).isEqualTo(1001L);
        assertThat(saved.getAuthorId()).isEqualTo(1L);
        assertThat(saved.getExternalSource()).isEqualTo("GITHUB");
        assertThat(saved.getExternalCommentId()).isEqualTo(8888L);
        assertThat(saved.getExternalAuthorName()).isEqualTo("reviewer-kim (GitHub)");
        assertThat(saved.getBody()).isEqualTo("PR 코드 리뷰 반영 완료했습니다.");

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.atLeastOnce()).publishEvent(eventCaptor.capture());
        IssueCommentCreatedEvent createdEvent = eventCaptor.getAllValues().stream()
                .filter(IssueCommentCreatedEvent.class::isInstance)
                .map(IssueCommentCreatedEvent.class::cast)
                .findFirst()
                .orElseThrow();
        assertThat(createdEvent.shareToGithub()).isFalse();
        assertThat(createdEvent.commentId()).isEqualTo(901L);
    }

    @Test
    void verifyAndProcess_blocksEchoedNexusMarkerDuplicateExternalIdAndPlainIssues() throws Exception {
        String echoedJson = """
                {
                  "action": "created",
                  "issue": {
                    "number": 77,
                    "pull_request": {"url": "https://api.github.com/repos/nexus-eng/core/pulls/77"}
                  },
                  "comment": {
                    "id": 9001,
                    "body": "[NEXUS-1] Alice\\n안녕하세요\\n\\n<!-- nexus-comment-id:42 -->",
                    "user": {"login": "nexus-bot"}
                  }
                }
                """;
        byte[] echoedBytes = echoedJson.getBytes(StandardCharsets.UTF_8);
        when(bindingRepository.findById(50L)).thenReturn(Optional.of(binding));
        when(integrationRepository.findById(10L)).thenReturn(Optional.of(integration));
        when(deliveryRepository.existsById(any())).thenReturn(false);

        WebhookProcessResult echoResult = webhookService.verifyAndProcess(
                50L, "deliv-echo", "issue_comment", sign(RAW_SECRET, echoedBytes), echoedBytes
        );
        assertThat(echoResult.linkedIssueCount()).isZero();

        String plainIssueJson = """
                {
                  "action": "created",
                  "issue": {"number": 12},
                  "comment": {"id": 9002, "body": "일반 이슈 댓글", "user": {"login": "bob"}}
                }
                """;
        byte[] plainBytes = plainIssueJson.getBytes(StandardCharsets.UTF_8);
        WebhookProcessResult plainResult = webhookService.verifyAndProcess(
                50L, "deliv-plain", "issue_comment", sign(RAW_SECRET, plainBytes), plainBytes
        );
        assertThat(plainResult.linkedIssueCount()).isZero();

        String dupExtJson = """
                {
                  "action": "created",
                  "issue": {
                    "number": 77,
                    "pull_request": {"url": "https://api.github.com/repos/nexus-eng/core/pulls/77"}
                  },
                  "comment": {"id": 8888, "body": "재수신 코멘트", "user": {"login": "bob"}}
                }
                """;
        byte[] dupBytes = dupExtJson.getBytes(StandardCharsets.UTF_8);
        when(commentRepository.existsByExternalSourceAndExternalCommentId("GITHUB", 8888L)).thenReturn(true);

        WebhookProcessResult dupExtResult = webhookService.verifyAndProcess(
                50L, "deliv-dup-ext", "issue_comment", sign(RAW_SECRET, dupBytes), dupBytes
        );
        assertThat(dupExtResult.linkedIssueCount()).isZero();
        verify(commentRepository, never()).save(any());
    }

    private String sign(String secret, byte[] payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(payload));
    }
}
