package com.nexuswork;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.github.client.GithubClientPort;
import com.nexuswork.github.domain.GithubRepoBindingEntity;
import com.nexuswork.github.dto.GithubDtos.BindRepoRequest;
import com.nexuswork.github.dto.GithubDtos.CreateIntegrationRequest;
import com.nexuswork.github.dto.GithubDtos.IntegrationResponse;
import com.nexuswork.github.dto.GithubDtos.RepoBindingResponse;
import com.nexuswork.github.dto.GithubDtos.SimulateWebhookRequest;
import com.nexuswork.github.dto.GithubDtos.WebhookProcessResult;
import com.nexuswork.github.repository.GithubIntegrationRepository;
import com.nexuswork.github.repository.GithubRepoBindingRepository;
import com.nexuswork.github.service.GithubService;
import com.nexuswork.github.service.GithubWebhookService;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ActivityLogResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.AttachmentResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.NotificationSummaryResponse;
import com.nexuswork.linksearch.service.AttachmentService;
import com.nexuswork.linksearch.service.AttachmentService.LoadedAttachment;
import com.nexuswork.linksearch.service.EntityLinkService;
import com.nexuswork.linksearch.service.NotificationService;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.CreateProjectRequest;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardSummaryResponse;
import com.nexuswork.tracker.dto.DashboardDtos.WbsGanttItemResponse;
import com.nexuswork.tracker.dto.IssueCommentDtos.CreateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentResponse;
import com.nexuswork.tracker.dto.IssueCommentDtos.UpdateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.WatcherSummaryResponse;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.dto.ProjectResponse;
import com.nexuswork.tracker.service.DashboardService;
import com.nexuswork.tracker.service.IssueService;
import com.nexuswork.tracker.service.IssueWatcherService;
import com.nexuswork.tracker.service.ProjectService;
import com.nexuswork.wiki.dto.PageDtos.CreatePageRequest;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
import com.nexuswork.wiki.dto.SpaceDtos.CreateSpaceRequest;
import com.nexuswork.wiki.dto.SpaceDtos.SpaceResponse;
import com.nexuswork.wiki.service.PageService;
import com.nexuswork.wiki.service.SpaceService;
import com.nexuswork.workspace.dto.AddWorkspaceMemberRequest;
import com.nexuswork.workspace.dto.AuthResponse;
import com.nexuswork.workspace.dto.CreateWorkspaceRequest;
import com.nexuswork.workspace.dto.RegisterRequest;
import com.nexuswork.workspace.dto.WorkspaceSummaryResponse;
import com.nexuswork.workspace.service.AuthService;
import com.nexuswork.workspace.service.WorkspaceService;
import com.nexuswork.common.security.AesGcmCryptoService;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 1단계 대댓글/소프트삭제/@멘션, 보고자/워처 자동 등록, 태스크 첨부파일 5개 동시성 상한, GitHub PR 코멘트 양방향 동기화를 통합 검증한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class CommentWatcherAttachmentIntegrationTest {

    private final AuthService authService;
    private final WorkspaceService workspaceService;
    private final ProjectService projectService;
    private final IssueService issueService;
    private final IssueWatcherService issueWatcherService;
    private final DashboardService dashboardService;
    private final AttachmentService attachmentService;
    private final EntityLinkService entityLinkService;
    private final NotificationService notificationService;
    private final SpaceService spaceService;
    private final PageService pageService;
    private final GithubService githubService;
    private final GithubWebhookService githubWebhookService;
    private final GithubRepoBindingRepository bindingRepository;
    private final GithubIntegrationRepository integrationRepository;
    private final AesGcmCryptoService cryptoService;

    @MockBean
    private GithubClientPort githubClientPort;

    CommentWatcherAttachmentIntegrationTest(
            AuthService authService,
            WorkspaceService workspaceService,
            ProjectService projectService,
            IssueService issueService,
            IssueWatcherService issueWatcherService,
            DashboardService dashboardService,
            AttachmentService attachmentService,
            EntityLinkService entityLinkService,
            NotificationService notificationService,
            SpaceService spaceService,
            PageService pageService,
            GithubService githubService,
            GithubWebhookService githubWebhookService,
            GithubRepoBindingRepository bindingRepository,
            GithubIntegrationRepository integrationRepository,
            AesGcmCryptoService cryptoService
    ) {
        this.authService = authService;
        this.workspaceService = workspaceService;
        this.projectService = projectService;
        this.issueService = issueService;
        this.issueWatcherService = issueWatcherService;
        this.dashboardService = dashboardService;
        this.attachmentService = attachmentService;
        this.entityLinkService = entityLinkService;
        this.notificationService = notificationService;
        this.spaceService = spaceService;
        this.pageService = pageService;
        this.githubService = githubService;
        this.githubWebhookService = githubWebhookService;
        this.bindingRepository = bindingRepository;
        this.integrationRepository = integrationRepository;
        this.cryptoService = cryptoService;
    }

    @Test
    void commentThreads_editSoftDelete_andMentionActivitiesWorkEndToEnd() {
        AuthResponse aliceAuth = authService.register(new RegisterRequest("cmt-alice@nexuswork.local", "password123", "Alice"));
        AuthResponse bobAuth = authService.register(new RegisterRequest("cmt-bob@nexuswork.local", "password123", "Bob"));
        AuthenticatedUser alice = new AuthenticatedUser(aliceAuth.user().id(), aliceAuth.user().email(), aliceAuth.user().displayName());
        AuthenticatedUser bob = new AuthenticatedUser(bobAuth.user().id(), bobAuth.user().email(), bobAuth.user().displayName());

        WorkspaceSummaryResponse workspace = workspaceService.createWorkspace(
                alice.userId(), new CreateWorkspaceRequest("cmt-ws", "Comment WS", null)
        );
        workspaceService.addMember(workspace.id(), alice.userId(), new AddWorkspaceMemberRequest(bob.email(), WorkspaceRole.MEMBER));
        ProjectResponse project = projectService.createProject(
                workspace.id(), alice.userId(), new CreateProjectRequest("CMT", "Comment Proj", null)
        );
        IssueSummaryResponse issue = issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "댓글 스레드 테스트 이슈", null, IssueType.TASK, IssuePriority.MEDIUM, null, null, null, bob.userId(), 2
        ));

        IssueCommentResponse rootA = issueService.addComment(workspace.id(), project.id(), issue.id(), alice,
                new CreateCommentRequest("@Bob API 응답 확인 부탁드립니다.", null, false, List.of(bob.userId())));
        List<ActivityLogResponse> activities = entityLinkService.listRecentActivities(workspace.id(), alice.userId(), 20);
        assertThat(activities).anySatisfy(logItem -> {
            assertThat(logItem.actionType()).isEqualTo("COMMENT_MENTION");
            assertThat(logItem.detail()).contains("멤버 1명");
        });

        NotificationSummaryResponse bobInbox = notificationService.listMyNotifications(workspace.id(), bob.userId());
        assertThat(bobInbox.unreadCount()).isEqualTo(1L);
        assertThat(bobInbox.notifications().get(0).notificationType()).isEqualTo("COMMENT_MENTION");
        assertThat(bobInbox.notifications().get(0).issueKey()).isEqualTo(issue.issueKey());
        notificationService.markAllAsRead(workspace.id(), bob.userId());
        assertThat(notificationService.listMyNotifications(workspace.id(), bob.userId()).unreadCount()).isZero();

        DashboardSummaryResponse dash = dashboardService.getDashboardSummary(workspace.id(), project.id(), alice.userId());
        assertThat(dash.totalCount()).isEqualTo(1L);
        assertThat(dash.watchedIssues()).hasSize(1);
        List<WbsGanttItemResponse> gantt = dashboardService.getWbsGanttItems(workspace.id(), project.id(), alice.userId());
        assertThat(gantt).hasSize(1);

        IssueCommentResponse replyB = issueService.addComment(workspace.id(), project.id(), issue.id(), bob,
                new CreateCommentRequest("확인 후 수정했습니다.", rootA.id(), false, List.of()));

        assertThatThrownBy(() -> issueService.addComment(workspace.id(), project.id(), issue.id(), alice,
                new CreateCommentRequest("2단계 답글 불가", replyB.id(), false, List.of())))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        assertThatThrownBy(() -> issueService.updateComment(
                workspace.id(), project.id(), issue.id(), replyB.id(), alice, new UpdateCommentRequest("타인 수정")
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        IssueCommentResponse editedReply = issueService.updateComment(
                workspace.id(), project.id(), issue.id(), replyB.id(), bob, new UpdateCommentRequest("테스트까지 완료했습니다.")
        );
        assertThat(editedReply.edited()).isTrue();
        assertThat(editedReply.body()).isEqualTo("테스트까지 완료했습니다.");

        // Soft delete rootA while replyB is active -> rootA remains masked
        issueService.deleteComment(workspace.id(), project.id(), issue.id(), rootA.id(), alice);
        List<IssueCommentResponse> afterRootDelete = issueService.listComments(workspace.id(), project.id(), issue.id(), alice.userId());
        assertThat(afterRootDelete).hasSize(1);
        assertThat(afterRootDelete.get(0).deleted()).isTrue();
        assertThat(afterRootDelete.get(0).body()).isEqualTo("삭제된 댓글입니다.");
        assertThat(afterRootDelete.get(0).replies()).hasSize(1);

        IssueSummaryResponse summaryDuringActiveReply = issueService.getIssueByKey(workspace.id(), issue.issueKey(), alice.userId());
        assertThat(summaryDuringActiveReply.commentCount()).isEqualTo(1L);

        // Soft delete childless root -> completely hidden
        IssueCommentResponse rootX = issueService.addComment(workspace.id(), project.id(), issue.id(), bob,
                new CreateCommentRequest("단독 삭제될 댓글"));
        issueService.deleteComment(workspace.id(), project.id(), issue.id(), rootX.id(), bob);
        assertThat(issueService.listComments(workspace.id(), project.id(), issue.id(), alice.userId()))
                .extracting(IssueCommentResponse::id)
                .doesNotContain(rootX.id());

        // Soft delete last active reply under rootA -> rootA also hidden
        issueService.deleteComment(workspace.id(), project.id(), issue.id(), replyB.id(), alice);
        assertThat(issueService.listComments(workspace.id(), project.id(), issue.id(), alice.userId())).isEmpty();
    }

    @Test
    void reporterChange_andWatchersWorkEndToEnd() {
        AuthResponse aliceAuth = authService.register(new RegisterRequest("watch-alice@nexuswork.local", "password123", "Alice"));
        AuthResponse bobAuth = authService.register(new RegisterRequest("watch-bob@nexuswork.local", "password123", "Bob"));
        AuthResponse outsiderAuth = authService.register(new RegisterRequest("watch-out@nexuswork.local", "password123", "Outsider"));
        AuthenticatedUser alice = new AuthenticatedUser(aliceAuth.user().id(), aliceAuth.user().email(), aliceAuth.user().displayName());

        WorkspaceSummaryResponse workspace = workspaceService.createWorkspace(
                alice.userId(), new CreateWorkspaceRequest("watch-ws", "Watch WS", null)
        );
        workspaceService.addMember(workspace.id(), alice.userId(), new AddWorkspaceMemberRequest(bobAuth.user().email(), WorkspaceRole.MEMBER));
        ProjectResponse project = projectService.createProject(
                workspace.id(), alice.userId(), new CreateProjectRequest("WTC", "Watch Proj", null)
        );
        IssueSummaryResponse issue = issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "보고자/워처 테스트 이슈", null, IssueType.TASK, IssuePriority.HIGH, null, null, null, null, null
        ));

        WatcherSummaryResponse initialWatchers = issueWatcherService.listWatchers(workspace.id(), project.id(), issue.id(), alice.userId());
        assertThat(initialWatchers.watching()).isTrue();
        assertThat(initialWatchers.watchers()).extracting(w -> w.userId()).containsExactly(alice.userId());

        assertThatThrownBy(() -> issueService.updateReporter(
                workspace.id(), project.id(), issue.id(), alice, outsiderAuth.user().id()
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        IssueSummaryResponse updatedIssue = issueService.updateReporter(
                workspace.id(), project.id(), issue.id(), alice, bobAuth.user().id()
        );
        assertThat(updatedIssue.reporterId()).isEqualTo(bobAuth.user().id());

        WatcherSummaryResponse afterReporterWatchers = issueWatcherService.listWatchers(workspace.id(), project.id(), issue.id(), alice.userId());
        assertThat(afterReporterWatchers.watchers()).extracting(w -> w.userId())
                .containsExactlyInAnyOrder(alice.userId(), bobAuth.user().id());

        WatcherSummaryResponse toggled = issueWatcherService.toggleWatch(workspace.id(), project.id(), issue.id(), bobAuth.user().id());
        assertThat(toggled.watching()).isFalse();
        assertThat(toggled.watchers()).extracting(w -> w.userId()).containsExactly(alice.userId());

        WatcherSummaryResponse addedBack = issueWatcherService.addWatcher(
                workspace.id(), project.id(), issue.id(), bobAuth.user().id(), alice.userId()
        );
        assertThat(addedBack.watchers()).extracting(w -> w.userId())
                .containsExactlyInAnyOrder(alice.userId(), bobAuth.user().id());

        WatcherSummaryResponse removed = issueWatcherService.removeWatcher(
                workspace.id(), project.id(), issue.id(), bobAuth.user().id(), alice.userId()
        );
        assertThat(removed.watchers()).extracting(w -> w.userId()).containsExactly(alice.userId());
    }

    @Test
    void issueAttachments_concurrentLimit5_deleteReuploadAndPageExemptionWork() throws Exception {
        AuthResponse aliceAuth = authService.register(new RegisterRequest("file-alice@nexuswork.local", "password123", "Alice"));
        AuthenticatedUser alice = new AuthenticatedUser(aliceAuth.user().id(), aliceAuth.user().email(), aliceAuth.user().displayName());
        WorkspaceSummaryResponse workspace = workspaceService.createWorkspace(
                alice.userId(), new CreateWorkspaceRequest("file-ws", "File WS", null)
        );
        ProjectResponse project = projectService.createProject(
                workspace.id(), alice.userId(), new CreateProjectRequest("FILE", "File Proj", null)
        );
        IssueSummaryResponse issue = issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "첨부 5개 상한 테스트", null, IssueType.TASK, IssuePriority.MEDIUM, null, null, null, alice.userId(), 1
        ));

        int totalThreads = 6;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int index = 0; index < totalThreads; index++) {
            final int fileNum = index;
            Callable<Boolean> task = () -> {
                ready.countDown();
                start.await();
                MockMultipartFile file = new MockMultipartFile(
                        "file",
                        "spec-" + fileNum + ".txt",
                        "text/plain",
                        ("content-" + fileNum).getBytes(StandardCharsets.UTF_8)
                );
                try {
                    attachmentService.upload(workspace.id(), EntityType.ISSUE, issue.id(), alice.userId(), alice.displayName(), file);
                    return true;
                } catch (BusinessException ex) {
                    if (ex.getErrorCode() == ErrorCode.INVALID_INPUT) {
                        return false;
                    }
                    throw ex;
                }
            };
            futures.add(executor.submit(task));
        }

        ready.await();
        start.countDown();

        int successCount = 0;
        int rejectedCount = 0;
        for (Future<Boolean> future : futures) {
            if (Boolean.TRUE.equals(future.get())) {
                successCount++;
            } else {
                rejectedCount++;
            }
        }
        executor.shutdown();

        assertThat(successCount).isEqualTo(5);
        assertThat(rejectedCount).isEqualTo(1);

        List<AttachmentResponse> storedFiles = attachmentService.listByEntity(
                workspace.id(), EntityType.ISSUE, issue.id(), alice.userId()
        );
        assertThat(storedFiles).hasSize(5);

        AttachmentResponse targetDelete = storedFiles.get(0);
        LoadedAttachment beforeDelete = attachmentService.loadForDownload(workspace.id(), targetDelete.id(), alice.userId());
        assertThat(beforeDelete.resource().exists()).isTrue();

        attachmentService.deleteAttachment(workspace.id(), targetDelete.id(), alice.userId());
        assertThat(attachmentService.listByEntity(workspace.id(), EntityType.ISSUE, issue.id(), alice.userId())).hasSize(4);
        assertThat(beforeDelete.resource().exists()).isFalse();

        MockMultipartFile replacement = new MockMultipartFile(
                "file", "replacement.txt", "text/plain", "replaced".getBytes(StandardCharsets.UTF_8)
        );
        attachmentService.upload(workspace.id(), EntityType.ISSUE, issue.id(), alice.userId(), alice.displayName(), replacement);
        assertThat(attachmentService.listByEntity(workspace.id(), EntityType.ISSUE, issue.id(), alice.userId())).hasSize(5);

        // Knowledge PAGE remains exempt from the 5-attachment cap
        SpaceResponse space = spaceService.createSpace(workspace.id(), alice.userId(), new CreateSpaceRequest("DOC", "Docs", null));
        PageDetailResponse page = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(null, "Unlimited Page", null));
        for (int index = 0; index < 6; index++) {
            MockMultipartFile pageFile = new MockMultipartFile(
                    "file", "page-" + index + ".txt", "text/plain", ("page-" + index).getBytes(StandardCharsets.UTF_8)
            );
            attachmentService.upload(workspace.id(), EntityType.PAGE, page.id(), alice.userId(), alice.displayName(), pageFile);
        }
        assertThat(attachmentService.listByEntity(workspace.id(), EntityType.PAGE, page.id(), alice.userId())).hasSize(6);
    }

    @Test
    void githubPrComments_bidirectionalSyncAndEchoPreventionWorkEndToEnd() throws Exception {
        AuthResponse devAuth = authService.register(new RegisterRequest("gh-sync@nexuswork.local", "password123", "GhSync"));
        AuthenticatedUser dev = new AuthenticatedUser(devAuth.user().id(), devAuth.user().email(), devAuth.user().displayName());
        WorkspaceSummaryResponse workspace = workspaceService.createWorkspace(
                dev.userId(), new CreateWorkspaceRequest("ghsync-ws", "GH Sync WS", null)
        );
        ProjectResponse project = projectService.createProject(
                workspace.id(), dev.userId(), new CreateProjectRequest("GSY", "GH Sync Proj", null)
        );
        IssueSummaryResponse issue = issueService.createIssue(workspace.id(), project.id(), dev, new CreateIssueRequest(
                "양방향 PR 코멘트 동기화", null, IssueType.STORY, IssuePriority.HIGH, null, null, null, dev.userId(), 3
        ));

        IntegrationResponse integration = githubService.createIntegration(workspace.id(), dev.userId(), new CreateIntegrationRequest(
                "SyncGH", "nexus-org", "ghp_sync_pat_secret_1234", "sync-webhook-secret-99"
        ));
        RepoBindingResponse binding = githubService.bindRepository(workspace.id(), dev.userId(), new BindRepoRequest(
                integration.id(), project.id(), "nexus-org/sync-repo", "main", false, null, null, null
        ));

        githubWebhookService.simulateWebhook(workspace.id(), binding.id(), dev,
                new SimulateWebhookRequest("PR_OPEN", issue.issueKey(), null, "gh-dev"));

        clearInvocations(githubClientPort);
        when(githubClientPort.postPullRequestComment(any(), eq("nexus-org/sync-repo"), anyInt(), any()))
                .thenReturn(55501L);

        // Opt-out comment does NOT trigger outbound GitHub post
        issueService.addComment(workspace.id(), project.id(), issue.id(), dev,
                new CreateCommentRequest("내부 전용 코멘트", null, false, List.of()));
        verify(githubClientPort, never()).postPullRequestComment(any(), any(), anyInt(), any());

        // Opt-in comment posts to OPEN PR with echo marker
        IssueCommentResponse sharedComment = issueService.addComment(workspace.id(), project.id(), issue.id(), dev,
                new CreateCommentRequest("PR 반영 부탁드립니다.", null, true, List.of()));
        verify(githubClientPort).postPullRequestComment(any(), eq("nexus-org/sync-repo"), anyInt(), any());

        // Echoed GitHub webhook containing <!-- nexus-comment-id:{id} --> must be ignored
        GithubRepoBindingEntity bindingEntity = bindingRepository.findById(binding.id()).orElseThrow();
        String webhookSecret = cryptoService.decrypt(
                integrationRepository.findById(bindingEntity.getIntegrationId()).orElseThrow().getWebhookSecretEnc()
        );
        int prNum = 100 + (int) Long.parseLong(issue.issueKey().split("-")[1]);
        String echoPayload = """
                {
                  "action": "created",
                  "issue": {
                    "number": %d,
                    "pull_request": {"url": "https://api.github.com/repos/nexus-org/sync-repo/pulls/%d"}
                  },
                  "comment": {
                    "id": 55502,
                    "body": "[%s] GhSync\\nPR 반영 부탁드립니다.\\n\\n<!-- nexus-comment-id:%d -->",
                    "user": {"login": "nexus-app"}
                  }
                }
                """.formatted(prNum, prNum, issue.issueKey(), sharedComment.id());
        byte[] echoBytes = echoPayload.getBytes(StandardCharsets.UTF_8);
        WebhookProcessResult echoResult = githubWebhookService.verifyAndProcess(
                binding.id(), "echo-delivery-1", "issue_comment", hmacHeader(webhookSecret, echoBytes), echoBytes
        );
        assertThat(echoResult.linkedIssueCount()).isZero();

        // External inbound GitHub PR comment simulation syncs into issue comments
        WebhookProcessResult inboundResult = githubWebhookService.simulateWebhook(
                workspace.id(), binding.id(), dev,
                new SimulateWebhookRequest("PR_COMMENT", issue.issueKey(), null, "gh-reviewer", "외부 리뷰어 코멘트")
        );
        assertThat(inboundResult.linkedIssueCount()).isEqualTo(1);

        List<IssueCommentResponse> comments = issueService.listComments(workspace.id(), project.id(), issue.id(), dev.userId());
        assertThat(comments).hasSize(3);
        IssueCommentResponse syncedInbound = comments.get(2);
        assertThat(syncedInbound.externalSource()).isEqualTo("GITHUB");
        assertThat(syncedInbound.externalAuthorName()).isEqualTo("gh-reviewer (GitHub)");
        assertThat(syncedInbound.body()).isEqualTo("외부 리뷰어 코멘트");
    }

    private String hmacHeader(String secret, byte[] payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(payload));
    }
}
