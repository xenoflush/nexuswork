package com.nexuswork;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.DeriveIssueFromPageRequest;
import com.nexuswork.linksearch.service.AttachmentService;
import com.nexuswork.linksearch.service.EntityLinkService;
import com.nexuswork.linksearch.service.UnifiedSearchService;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.CreateProjectRequest;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.dto.MoveIssueRequest;
import com.nexuswork.tracker.service.IssueService;
import com.nexuswork.tracker.service.ProjectService;
import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.dto.PageDtos.CreatePageRequest;
import com.nexuswork.wiki.dto.PageDtos.MovePageRequest;
import com.nexuswork.wiki.dto.PageDtos.PageBreadcrumbResponse;
import com.nexuswork.wiki.dto.PageDtos.UpdatePagePermissionsRequest;
import com.nexuswork.wiki.dto.PageDtos.UpdatePageRequest;
import com.nexuswork.wiki.dto.SpaceDtos.CreateSpaceRequest;
import com.nexuswork.wiki.service.PageService;
import com.nexuswork.wiki.service.SpaceService;
import com.nexuswork.workspace.dto.AddWorkspaceMemberRequest;
import com.nexuswork.workspace.dto.CreateWorkspaceRequest;
import com.nexuswork.workspace.dto.RegisterRequest;
import com.nexuswork.workspace.service.AuthService;
import com.nexuswork.workspace.service.WorkspaceService;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 동시 이슈 채번, Closure Table 계층 이동 및 사이클 차단, 상속 ACL/IDOR 방어, 양방향 링크, 첨부파일 보안을 통합 검증한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class KnowledgeWorkIntegrationTest {

    private final AuthService authService;
    private final WorkspaceService workspaceService;
    private final ProjectService projectService;
    private final IssueService issueService;
    private final SpaceService spaceService;
    private final PageService pageService;
    private final EntityLinkService entityLinkService;
    private final UnifiedSearchService unifiedSearchService;
    private final AttachmentService attachmentService;

    KnowledgeWorkIntegrationTest(
            AuthService authService,
            WorkspaceService workspaceService,
            ProjectService projectService,
            IssueService issueService,
            SpaceService spaceService,
            PageService pageService,
            EntityLinkService entityLinkService,
            UnifiedSearchService unifiedSearchService,
            AttachmentService attachmentService
    ) {
        this.authService = authService;
        this.workspaceService = workspaceService;
        this.projectService = projectService;
        this.issueService = issueService;
        this.spaceService = spaceService;
        this.pageService = pageService;
        this.entityLinkService = entityLinkService;
        this.unifiedSearchService = unifiedSearchService;
        this.attachmentService = attachmentService;
    }

    @Test
    void concurrentIssueCreation_generatesUniqueSequentialKeysAndMovesLexoRankCleanly() throws Exception {
        var aliceAuth = authService.register(
                new RegisterRequest("conc-alice@nexuswork.local", "password123", "Alice")
        );
        AuthenticatedUser alice = new AuthenticatedUser(
                aliceAuth.user().id(), aliceAuth.user().email(), aliceAuth.user().displayName()
        );
        var workspace = workspaceService.createWorkspace(
                alice.userId(), new CreateWorkspaceRequest("conc-ws", "Concurrency WS", null)
        );
        var project = projectService.createProject(
                workspace.id(), alice.userId(), new CreateProjectRequest("CONC", "Concurrency", null)
        );

        int count = 8;
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch ready = new CountDownLatch(1);
        List<Callable<IssueSummaryResponse>> tasks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int idx = i;
            tasks.add(() -> {
                ready.await();
                return issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                        "Concurrent Issue " + idx, null, IssueType.TASK, IssuePriority.MEDIUM,
                        null, null, null, null, null
                ));
            });
        }

        List<Future<IssueSummaryResponse>> futures = new ArrayList<>();
        for (Callable<IssueSummaryResponse> task : tasks) {
            futures.add(pool.submit(task));
        }
        ready.countDown();

        Set<String> keys = new HashSet<>();
        for (Future<IssueSummaryResponse> f : futures) {
            keys.add(f.get().issueKey());
        }
        pool.shutdown();

        assertThat(keys).hasSize(count);
        for (int i = 1; i <= count; i++) {
            assertThat(keys).contains("CONC-" + i);
        }

        List<IssueSummaryResponse> ordered = issueService.listIssues(
                workspace.id(), project.id(), alice.userId(), null, false, null, null, null, 50, 0
        );
        IssueSummaryResponse first = ordered.get(0);
        IssueSummaryResponse second = ordered.get(1);
        IssueSummaryResponse last = ordered.get(ordered.size() - 1);

        issueService.moveIssue(workspace.id(), project.id(), last.id(), alice,
                new MoveIssueRequest(null, null, false, first.id(), second.id()));

        List<IssueSummaryResponse> reordered = issueService.listIssues(
                workspace.id(), project.id(), alice.userId(), null, false, null, null, null, 50, 0
        );
        assertThat(reordered.get(0).id()).isEqualTo(first.id());
        assertThat(reordered.get(1).id()).isEqualTo(last.id());
        assertThat(reordered.get(2).id()).isEqualTo(second.id());
    }

    @Test
    void wikiClosureMove_cyclePrevention_optimisticLock_andInheritedAclSecurity() {
        var aliceAuth = authService.register(
                new RegisterRequest("sec-alice@nexuswork.local", "password123", "Alice")
        );
        var bobAuth = authService.register(
                new RegisterRequest("sec-bob@nexuswork.local", "password123", "Bob")
        );
        AuthenticatedUser alice = new AuthenticatedUser(
                aliceAuth.user().id(), aliceAuth.user().email(), aliceAuth.user().displayName()
        );
        AuthenticatedUser bob = new AuthenticatedUser(
                bobAuth.user().id(), bobAuth.user().email(), bobAuth.user().displayName()
        );

        var workspace = workspaceService.createWorkspace(
                alice.userId(), new CreateWorkspaceRequest("sec-ws", "Security WS", null)
        );
        workspaceService.addMember(
                workspace.id(), alice.userId(), new AddWorkspaceMemberRequest(bob.email(), WorkspaceRole.MEMBER)
        );
        var project = projectService.createProject(
                workspace.id(), alice.userId(), new CreateProjectRequest("SEC", "Security Project", null)
        );
        var space = spaceService.createSpace(
                workspace.id(), alice.userId(), new CreateSpaceRequest("SECW", "Security Wiki", null)
        );

        var root = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(null, "Root", null));
        var parentA = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(root.id(), "SecretParent", null));
        var childB = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(parentA.id(), "SecretChild 결제비공개", null));
        var branchC = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(root.id(), "PublicBranch", null));

        // Move SecretChild under PublicBranch, verify breadcrumbs, then move back under SecretParent
        pageService.movePage(workspace.id(), childB.id(), alice, new MovePageRequest(branchC.id(), null, null));
        List<PageBreadcrumbResponse> movedCrumbs = pageService.getBreadcrumbs(workspace.id(), childB.id(), alice.userId());
        assertThat(movedCrumbs).extracting(PageBreadcrumbResponse::title)
                .containsExactly("Root", "PublicBranch", "SecretChild 결제비공개");

        pageService.movePage(workspace.id(), childB.id(), alice, new MovePageRequest(parentA.id(), null, null));

        // Moving an ancestor under its descendant must trigger PAGE_CYCLE_DETECTED
        assertThatThrownBy(() -> pageService.movePage(
                workspace.id(), root.id(), alice, new MovePageRequest(childB.id(), null, null)
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAGE_CYCLE_DETECTED);

        // Optimistic lock conflict on stale expectedVersion
        String validJson = "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"기밀 정책\"}]}]}";
        pageService.updatePage(workspace.id(), childB.id(), alice,
                new UpdatePageRequest("SecretChild 결제비공개", validJson, 1, "v2 update"));
        assertThatThrownBy(() -> pageService.updatePage(
                workspace.id(), childB.id(), alice,
                new UpdatePageRequest("Stale", validJson, 1, "stale")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VERSION_CONFLICT);

        // Derive tracker issue from SecretChild -> links PAGE -> ISSUE
        var derived = entityLinkService.deriveIssueFromPage(
                workspace.id(),
                childB.id(),
                alice,
                new DeriveIssueFromPageRequest(project.id(), "기밀 이슈", "상세", IssueType.TASK,
                        IssuePriority.HIGH, null, alice.userId(), true)
        );
        assertThat(entityLinkService.getIssueBacklinks(workspace.id(), derived.issue().id(), alice.userId()))
                .extracting(b -> b.pageId())
                .containsExactly(childB.id());

        // Restrict SecretParent VIEW exclusively to Alice
        pageService.updatePermissions(workspace.id(), parentA.id(), alice.userId(),
                new UpdatePagePermissionsRequest(PagePermissionType.VIEW, List.of(alice.userId())));

        // Bob must be blocked by inherited ACL from SecretChild direct view, tree, search, and backlinks
        assertThatThrownBy(() -> pageService.getPage(workspace.id(), childB.id(), bob.userId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        assertThat(pageService.getVisibleTree(workspace.id(), space.id(), bob.userId()))
                .extracting(t -> t.id())
                .containsExactlyInAnyOrder(root.id(), branchC.id())
                .doesNotContain(parentA.id(), childB.id());

        assertThat(unifiedSearchService.search(workspace.id(), bob.userId(), "결제비공개", 20)).isEmpty();
        assertThat(unifiedSearchService.search(workspace.id(), alice.userId(), "결제비공개", 20))
                .extracting(r -> r.id())
                .contains(childB.id());

        assertThat(entityLinkService.getIssueBacklinks(workspace.id(), derived.issue().id(), bob.userId())).isEmpty();
    }

    @Test
    void attachmentService_blocksUnsafeExtensionsAndEnforcesWorkspaceAuthorization() {
        var aliceAuth = authService.register(
                new RegisterRequest("att-alice@nexuswork.local", "password123", "Alice")
        );
        var outsiderAuth = authService.register(
                new RegisterRequest("att-outsider@nexuswork.local", "password123", "Outsider")
        );
        AuthenticatedUser alice = new AuthenticatedUser(
                aliceAuth.user().id(), aliceAuth.user().email(), aliceAuth.user().displayName()
        );
        var workspace = workspaceService.createWorkspace(
                alice.userId(), new CreateWorkspaceRequest("att-ws", "Attachment WS", null)
        );
        var space = spaceService.createSpace(
                workspace.id(), alice.userId(), new CreateSpaceRequest("ATT", "Attachment Space", null)
        );
        var page = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(null, "Spec", null));

        MockMultipartFile htmlXssFile = new MockMultipartFile(
                "file", "payload.svg", "image/svg+xml", "<svg onload='alert(1)'/>".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> attachmentService.upload(
                workspace.id(), EntityType.PAGE, page.id(), alice.userId(), alice.displayName(), htmlXssFile
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_FILE);

        MockMultipartFile markdownFile = new MockMultipartFile(
                "file", "design-notes.md", "text/markdown", "# Design\nHello".getBytes(StandardCharsets.UTF_8)
        );
        var uploaded = attachmentService.upload(
                workspace.id(), EntityType.PAGE, page.id(), alice.userId(), alice.displayName(), markdownFile
        );
        assertThat(uploaded.originalFilename()).isEqualTo("design-notes.md");

        var loaded = attachmentService.loadForDownload(workspace.id(), uploaded.id(), alice.userId());
        assertThat(loaded.resource().exists()).isTrue();

        assertThatThrownBy(() -> attachmentService.loadForDownload(
                workspace.id(), uploaded.id(), outsiderAuth.user().id()
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }
}
