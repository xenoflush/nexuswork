package com.nexuswork;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.github.dto.GithubDtos.BindRepoRequest;
import com.nexuswork.github.dto.GithubDtos.CreateIntegrationRequest;
import com.nexuswork.github.dto.GithubDtos.CreateIssueBranchRequest;
import com.nexuswork.github.dto.GithubDtos.GenerateReleaseNotesRequest;
import com.nexuswork.github.dto.GithubDtos.SimulateWebhookRequest;
import com.nexuswork.github.service.GithubService;
import com.nexuswork.github.service.GithubWebhookService;
import com.nexuswork.linksearch.service.EntityLinkService;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueRelationType;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.CreateProjectRequest;
import com.nexuswork.tracker.dto.CreateSprintRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateChecklistItemRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateIssueRelationRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateLabelRequest;
import com.nexuswork.tracker.dto.UpdateIssueRequest;
import com.nexuswork.tracker.service.IssueService;
import com.nexuswork.tracker.service.ProjectService;
import com.nexuswork.tracker.service.SprintService;
import com.nexuswork.tracker.service.TaskEnhancementService;
import com.nexuswork.wiki.dto.SpaceDtos.CreateSpaceRequest;
import com.nexuswork.wiki.service.SpaceService;
import com.nexuswork.workspace.dto.CreateWorkspaceRequest;
import com.nexuswork.workspace.dto.RegisterRequest;
import com.nexuswork.workspace.service.AuthService;
import com.nexuswork.workspace.service.WorkspaceService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: Task 고도화(서브태스크/블로킹 사이클 차단, 체크리스트, 라벨, 내 작업, 이슈 낙관적 잠금) 및 GitHub 연동 전 과정을 통합 검증한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class TaskAndGithubIntegrationTest {

    private final AuthService authService;
    private final WorkspaceService workspaceService;
    private final ProjectService projectService;
    private final SprintService sprintService;
    private final IssueService issueService;
    private final TaskEnhancementService taskEnhancementService;
    private final SpaceService spaceService;
    private final GithubService githubService;
    private final GithubWebhookService githubWebhookService;
    private final EntityLinkService entityLinkService;

    TaskAndGithubIntegrationTest(
            AuthService authService,
            WorkspaceService workspaceService,
            ProjectService projectService,
            SprintService sprintService,
            IssueService issueService,
            TaskEnhancementService taskEnhancementService,
            SpaceService spaceService,
            GithubService githubService,
            GithubWebhookService githubWebhookService,
            EntityLinkService entityLinkService
    ) {
        this.authService = authService;
        this.workspaceService = workspaceService;
        this.projectService = projectService;
        this.sprintService = sprintService;
        this.issueService = issueService;
        this.taskEnhancementService = taskEnhancementService;
        this.spaceService = spaceService;
        this.githubService = githubService;
        this.githubWebhookService = githubWebhookService;
        this.entityLinkService = entityLinkService;
    }

    @Test
    void taskEnhancements_cycleChecks_optimisticLock_andMyTasksOverdueWorkCorrectly() {
        var auth = authService.register(new RegisterRequest("task-dev@nexuswork.local", "password123", "TaskDev"));
        AuthenticatedUser actor = new AuthenticatedUser(auth.user().id(), auth.user().email(), auth.user().displayName());
        var ws = workspaceService.createWorkspace(actor.userId(), new CreateWorkspaceRequest("task-ws", "Task WS", null));
        var proj = projectService.createProject(ws.id(), actor.userId(), new CreateProjectRequest("TASK", "Task Proj", null));

        var issueA = issueService.createIssue(ws.id(), proj.id(), actor, new CreateIssueRequest(
                "상위 스토리 A", null, IssueType.STORY, IssuePriority.HIGH, null, null, null, actor.userId(), 5
        ));
        var issueB = issueService.createIssue(ws.id(), proj.id(), actor, new CreateIssueRequest(
                "하위 태스크 B", null, IssueType.SUBTASK, IssuePriority.MEDIUM, null, null, issueA.id(), actor.userId(), 2
        ));
        var issueC = issueService.createIssue(ws.id(), proj.id(), actor, new CreateIssueRequest(
                "연관 태스크 C", null, IssueType.TASK, IssuePriority.LOW, null, null, null, actor.userId(), 1
        ));

        // Parent cycle check: setting A's parent to B must fail
        assertThatThrownBy(() -> taskEnhancementService.setIssueParent(ws.id(), proj.id(), issueA.id(), issueB.id(), actor.userId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ISSUE_CYCLE_DETECTED);

        // Blocking cycle check: A -> B -> C -> A must fail
        taskEnhancementService.addIssueRelation(ws.id(), proj.id(), issueA.id(), actor.userId(),
                new CreateIssueRelationRequest(issueB.id(), IssueRelationType.BLOCKS));
        taskEnhancementService.addIssueRelation(ws.id(), proj.id(), issueB.id(), actor.userId(),
                new CreateIssueRelationRequest(issueC.id(), IssueRelationType.BLOCKS));
        assertThatThrownBy(() -> taskEnhancementService.addIssueRelation(
                ws.id(), proj.id(), issueC.id(), actor.userId(),
                new CreateIssueRelationRequest(issueA.id(), IssueRelationType.BLOCKS)
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ISSUE_CYCLE_DETECTED);

        // Schedule + optimistic lock version check
        var updatedB = issueService.updateIssue(ws.id(), proj.id(), issueB.id(), actor, new UpdateIssueRequest(
                null, null, null, null, actor.userId(), 2, null,
                issueB.version(), LocalDate.now().minusDays(3), LocalDate.now().minusDays(1), true
        ));
        assertThatThrownBy(() -> issueService.updateIssue(ws.id(), proj.id(), issueB.id(), actor, new UpdateIssueRequest(
                "Stale Edit", null, null, null, actor.userId(), 2, null,
                issueB.version(), null, null, false
        )))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.VERSION_CONFLICT);
        assertThat(updatedB.version()).isGreaterThan(issueB.version());

        // Labels & checklist rollup
        var label = taskEnhancementService.createLabel(ws.id(), proj.id(), actor.userId(), new CreateLabelRequest("urgent", "#DC2626"));
        taskEnhancementService.attachLabel(ws.id(), proj.id(), issueB.id(), label.id(), actor.userId());
        var chk = taskEnhancementService.addChecklistItem(ws.id(), proj.id(), issueB.id(), actor.userId(),
                new CreateChecklistItemRequest("유닛 테스트 검증"));
        taskEnhancementService.toggleChecklistItem(ws.id(), proj.id(), issueB.id(), chk.id(), actor.userId());

        var overviews = taskEnhancementService.getProjectTaskOverviews(ws.id(), proj.id(), actor.userId());
        var overviewB = overviews.stream().filter(o -> o.issueId().equals(issueB.id())).findFirst().orElseThrow();
        assertThat(overviewB.checklistTotal()).isEqualTo(1L);
        assertThat(overviewB.checklistDone()).isEqualTo(1L);
        assertThat(overviewB.openBlockerCount()).isEqualTo(1L);
        assertThat(overviewB.labels()).extracting(l -> l.name()).containsExactly("urgent");

        var myTasks = taskEnhancementService.getMyTasks(ws.id(), actor.userId());
        var myB = myTasks.stream().filter(t -> t.id().equals(issueB.id())).findFirst().orElseThrow();
        assertThat(myB.overdue()).isTrue();
        assertThat(myB.openBlockerCount()).isEqualTo(1L);
    }

    @Test
    void githubWorkflow_branchSimulationAutoTransitionAndKnowledgeReleaseNotes() {
        var auth = authService.register(new RegisterRequest("gh-dev@nexuswork.local", "password123", "GhDev"));
        AuthenticatedUser actor = new AuthenticatedUser(auth.user().id(), auth.user().email(), auth.user().displayName());
        var ws = workspaceService.createWorkspace(actor.userId(), new CreateWorkspaceRequest("gh-ws", "GitHub WS", null));
        var proj = projectService.createProject(ws.id(), actor.userId(), new CreateProjectRequest("GH", "GitHub Proj", null));
        var space = spaceService.createSpace(ws.id(), actor.userId(), new CreateSpaceRequest("REL", "Release Docs", null));
        var sprint = sprintService.createSprint(ws.id(), proj.id(), actor.userId(), new CreateSprintRequest("Sprint GH", null, null, null));

        var issue = issueService.createIssue(ws.id(), proj.id(), actor, new CreateIssueRequest(
                "GitHub PR 자동 상태 전이 테스트", null, IssueType.STORY, IssuePriority.HIGH,
                proj.statuses().get(0).id(), sprint.id(), null, actor.userId(), 3
        ));

        var integration = githubService.createIntegration(ws.id(), actor.userId(), new CreateIntegrationRequest(
                "MainGitHub", "nexus-org", "ghp_realLookingSecretToken1234", "super-secret-hmac-key"
        ));
        assertThat(integration.tokenMasked()).isEqualTo("****1234");
        assertThat(integration.secretMasked()).isEqualTo("****-key");

        var binding = githubService.bindRepository(ws.id(), actor.userId(), new BindRepoRequest(
                integration.id(), proj.id(), "nexus-org/app-repo", "main", true,
                proj.statuses().get(1).id(), proj.statuses().get(2).id(), proj.statuses().get(3).id()
        ));

        githubService.createIssueBranch(ws.id(), issue.id(), actor.userId(),
                new CreateIssueBranchRequest(binding.id(), "main", null, false));

        // Simulate PR Open -> IN_PROGRESS, then PR Merge -> DONE
        githubWebhookService.simulateWebhook(ws.id(), binding.id(), actor,
                new SimulateWebhookRequest("PR_OPEN", issue.issueKey(), null, "gh-dev"));
        var inProgressIssue = issueService.getIssueByKey(ws.id(), issue.issueKey(), actor.userId());
        assertThat(inProgressIssue.statusCategory()).isEqualTo(StatusCategory.IN_PROGRESS);

        githubWebhookService.simulateWebhook(ws.id(), binding.id(), actor,
                new SimulateWebhookRequest("PR_MERGE", issue.issueKey(), null, "gh-dev"));
        var doneIssue = issueService.getIssueByKey(ws.id(), issue.issueKey(), actor.userId());
        assertThat(doneIssue.statusCategory()).isEqualTo(StatusCategory.DONE);

        var devPanel = githubService.getIssueDevPanel(ws.id(), issue.id(), actor.userId());
        assertThat(devPanel.branches()).isNotEmpty();
        assertThat(devPanel.pullRequests()).hasSize(1);
        assertThat(devPanel.pullRequests().get(0).merged()).isTrue();

        // Generate Knowledge Release Notes embedding the issue and PR link
        var releasePage = githubService.generateSprintReleaseNotes(ws.id(), actor,
                new GenerateReleaseNotesRequest(space.id(), sprint.id(), null));
        assertThat(releasePage.plainText()).contains(issue.issueKey(), "PR #");
        assertThat(entityLinkService.getIssueBacklinks(ws.id(), issue.id(), actor.userId()))
                .extracting(b -> b.pageId())
                .contains(releasePage.id());
    }
}
