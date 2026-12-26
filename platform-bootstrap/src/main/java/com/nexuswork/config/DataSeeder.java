package com.nexuswork.config;

import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.github.dto.GithubDtos.BindRepoRequest;
import com.nexuswork.github.dto.GithubDtos.CreateIntegrationRequest;
import com.nexuswork.github.dto.GithubDtos.IntegrationResponse;
import com.nexuswork.github.dto.GithubDtos.RepoBindingResponse;
import com.nexuswork.github.dto.GithubDtos.SimulateWebhookRequest;
import com.nexuswork.github.service.GithubService;
import com.nexuswork.github.service.GithubWebhookService;
import com.nexuswork.linksearch.dto.LinkSearchDtos.DeriveIssueFromPageRequest;
import com.nexuswork.linksearch.service.EntityLinkService;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueRelationType;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.CreateProjectRequest;
import com.nexuswork.tracker.dto.CreateSprintRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.CreateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentResponse;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.dto.ProjectResponse;
import com.nexuswork.tracker.dto.SprintLifecycleRequest;
import com.nexuswork.tracker.dto.SprintResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.ChecklistItemResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateChecklistItemRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateIssueRelationRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateLabelRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.LabelResponse;
import com.nexuswork.tracker.dto.UpdateIssueRequest;
import com.nexuswork.tracker.service.IssueService;
import com.nexuswork.tracker.service.ProjectService;
import com.nexuswork.tracker.service.SprintService;
import com.nexuswork.tracker.service.TaskEnhancementService;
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
import com.nexuswork.workspace.repository.UserRepository;
import com.nexuswork.workspace.service.AuthService;
import com.nexuswork.workspace.service.WorkspaceService;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 로컬 개발 환경에서 즉시 시연할 수 있도록 초기 사용자·워크스페이스·프로젝트·스프린트·태스크·위키·GitHub 연동 데이터를 멱등 시드한다.
 */
@Slf4j
@Component
@Profile({"local", "local-h2"})
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final AuthService authService;
    private final WorkspaceService workspaceService;
    private final ProjectService projectService;
    private final SprintService sprintService;
    private final IssueService issueService;
    private final TaskEnhancementService taskEnhancementService;
    private final SpaceService spaceService;
    private final PageService pageService;
    private final EntityLinkService entityLinkService;
    private final GithubService githubService;
    private final GithubWebhookService githubWebhookService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 사용자 테이블이 비어 있는 최초 기동 시에만 데모 데이터를 안전하게 생성한다.
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0L) {
            return;
        }

        AuthResponse aliceAuth = authService.register(
                new RegisterRequest("alice@nexuswork.local", "nexus1234!", "김아키 (PM)")
        );
        AuthResponse bobAuth = authService.register(
                new RegisterRequest("bob@nexuswork.local", "nexus1234!", "이개발 (Backend)")
        );

        AuthenticatedUser alice = new AuthenticatedUser(
                aliceAuth.user().id(), aliceAuth.user().email(), aliceAuth.user().displayName()
        );
        AuthenticatedUser bob = new AuthenticatedUser(
                bobAuth.user().id(), bobAuth.user().email(), bobAuth.user().displayName()
        );

        WorkspaceSummaryResponse workspace = workspaceService.createWorkspace(
                alice.userId(),
                new CreateWorkspaceRequest("nexus-eng", "NexusWork Engineering", "작업 트래커 · 지식 베이스 · GitHub 통합 제품 개발 워크스페이스")
        );
        workspaceService.addMember(
                workspace.id(),
                alice.userId(),
                new AddWorkspaceMemberRequest(bob.email(), WorkspaceRole.MEMBER)
        );

        ProjectResponse project = projectService.createProject(
                workspace.id(),
                alice.userId(),
                new CreateProjectRequest("NEXUS", "NexusWork Core Platform", "결제·협업 코어 플랫폼 트래킹")
        );

        Long todoStatusId = project.statuses().get(0).id();
        Long inProgressStatusId = project.statuses().get(1).id();
        Long reviewStatusId = project.statuses().get(2).id();
        Long doneStatusId = project.statuses().get(3).id();

        SprintResponse sprint1 = sprintService.createSprint(
                workspace.id(),
                project.id(),
                alice.userId(),
                new CreateSprintRequest("Sprint 1 - 통합 코어", "양방향 지식-작업 그래프 및 GitHub 연동 구축",
                        LocalDate.now(), LocalDate.now().plusDays(14))
        );
        sprintService.startSprint(workspace.id(), project.id(), sprint1.id(), alice.userId(),
                new SprintLifecycleRequest(LocalDate.now(), LocalDate.now().plusDays(14), null));

        sprintService.createSprint(
                workspace.id(),
                project.id(),
                alice.userId(),
                new CreateSprintRequest("Sprint 2 - 검색 및 고도화", "한국어 검색 튜닝 및 통계 대시보드", null, null)
        );

        IssueSummaryResponse issue1 = issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "결제 승인 타임아웃 재시도 정책 적용",
                "PG 타임아웃 발생 시 지수 백오프 및 멱등키 검증 로직을 반영합니다.",
                IssueType.STORY, IssuePriority.HIGH, inProgressStatusId, sprint1.id(), null, bob.userId(), 5
        ));
        IssueSummaryResponse issue2 = issueService.createIssue(workspace.id(), project.id(), bob, new CreateIssueRequest(
                "위키 문서 계층 트리 Closure Table 인덱스 점검",
                "서브트리 이동 시 사이클 방지 및 조회 성능을 검증합니다.",
                IssueType.TASK, IssuePriority.MEDIUM, reviewStatusId, sprint1.id(), null, bob.userId(), 3
        ));
        IssueSummaryResponse issue3 = issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "JWT 만료 시 자동 리프레시 인터셉터 검증",
                "401 응답 시 중복 리프레시 요청이 발생하지 않도록 큐잉 처리합니다.",
                IssueType.BUG, IssuePriority.HIGHEST, todoStatusId, sprint1.id(), null, alice.userId(), 2
        ));
        issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "초기 워크스페이스 RBAC 권한 모델 확정",
                "ADMIN / MEMBER / VIEWER 역할 정의 및 Guard 적용 완료",
                IssueType.TASK, IssuePriority.MEDIUM, doneStatusId, sprint1.id(), null, alice.userId(), 3
        ));

        issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "백로그: 다국어 검색 하이라이트 지원",
                "차기 스프린트에서 통합 검색 결과 키워드 하이라이트를 추가합니다.",
                IssueType.STORY, IssuePriority.LOW, todoStatusId, null, null, null, 5
        ));

        // Seed Task enhancements: due dates, labels, checklists, subtask, blocking dependency
        issueService.updateIssue(workspace.id(), project.id(), issue1.id(), alice, new UpdateIssueRequest(
                null, null, null, null, issue1.assigneeId(), issue1.storyPoints(), issue1.sprintId(),
                null, LocalDate.now().minusDays(1), LocalDate.now().plusDays(3), true
        ));
        issueService.updateIssue(workspace.id(), project.id(), issue3.id(), alice, new UpdateIssueRequest(
                null, null, null, null, issue3.assigneeId(), issue3.storyPoints(), issue3.sprintId(),
                null, LocalDate.now().minusDays(5), LocalDate.now().minusDays(1), true
        ));

        LabelResponse backendLabel = taskEnhancementService.createLabel(
                workspace.id(), project.id(), alice.userId(), new CreateLabelRequest("backend", "#2563EB")
        );
        LabelResponse securityLabel = taskEnhancementService.createLabel(
                workspace.id(), project.id(), alice.userId(), new CreateLabelRequest("security", "#DC2626")
        );
        taskEnhancementService.attachLabel(workspace.id(), project.id(), issue1.id(), backendLabel.id(), alice.userId());
        taskEnhancementService.attachLabel(workspace.id(), project.id(), issue3.id(), securityLabel.id(), alice.userId());

        ChecklistItemResponse chk1 = taskEnhancementService.addChecklistItem(
                workspace.id(), project.id(), issue1.id(), bob.userId(),
                new CreateChecklistItemRequest("지수 백오프 최대 재시도 횟수 상수화")
        );
        taskEnhancementService.toggleChecklistItem(workspace.id(), project.id(), issue1.id(), chk1.id(), bob.userId());
        taskEnhancementService.addChecklistItem(
                workspace.id(), project.id(), issue1.id(), bob.userId(),
                new CreateChecklistItemRequest("PG 샌드박스 타임아웃 통합 테스트 추가")
        );

        issueService.createIssue(workspace.id(), project.id(), bob, new CreateIssueRequest(
                "결제 멱등키 Redis 만료 시간 검증",
                "상위 스토리 NEXUS-1의 세부 검증 태스크입니다.",
                IssueType.SUBTASK, IssuePriority.MEDIUM, doneStatusId, sprint1.id(), issue1.id(), bob.userId(), 1
        ));

        taskEnhancementService.addIssueRelation(
                workspace.id(), project.id(), issue3.id(), alice.userId(),
                new CreateIssueRelationRequest(issue1.id(), IssueRelationType.BLOCKS)
        );

        SpaceResponse space = spaceService.createSpace(
                workspace.id(),
                alice.userId(),
                new CreateSpaceRequest("ENG", "Engineering Wiki", "아키텍처 설계서, PRD, 장애 대응 런북")
        );

        PageDetailResponse rootPage = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(
                null,
                "NexusWork 아키텍처 홈",
                buildDocJson("NexusWork는 작업 이슈, 지식 문서, GitHub PR을 단일 양방향 그래프로 연결합니다.", null)
        ));

        PageDetailResponse prdPage = pageService.createPage(workspace.id(), space.id(), alice, new CreatePageRequest(
                rootPage.id(),
                "결제 모듈 개편 PRD",
                buildDocJson("본 문서는 결제 안정성과 인증 보안 개선 요구사항을 정의합니다. 본문 아래에서 실시간 이슈 상태를 확인할 수 있습니다.",
                        issue1.issueKey())
        ));

        pageService.createPage(workspace.id(), space.id(), bob, new CreatePageRequest(
                prdPage.id(),
                "장애 대응 Runbook - 결제 지연",
                buildDocJson("결제 승인 지연 알람 발생 시 PG 상태 확인 후 아래 트래킹 티켓에 즉시 기록합니다.",
                        issue2.issueKey())
        ));

        entityLinkService.deriveIssueFromPage(workspace.id(), prdPage.id(), alice, new DeriveIssueFromPageRequest(
                project.id(),
                "PRD 기반: 결제 웹훅 서명 검증 강화",
                "결제 모듈 개편 PRD에서 파생된 보안 점검 티켓입니다.",
                IssueType.STORY,
                IssuePriority.HIGH,
                sprint1.id(),
                bob.userId(),
                true
        ));

        // Seed GitHub integration + repository binding + initial simulated branch/commit/PR
        IntegrationResponse integration = githubService.createIntegration(
                workspace.id(),
                alice.userId(),
                new CreateIntegrationRequest(
                        "NexusWork GitHub Org",
                        "nexus-eng",
                        "ghp_local_demo_token_0000_replace_me",
                        "nexus-local-webhook-secret-2026"
                )
        );
        RepoBindingResponse binding = githubService.bindRepository(
                workspace.id(),
                alice.userId(),
                new BindRepoRequest(
                        integration.id(),
                        project.id(),
                        "nexus-eng/nexus-core",
                        "main",
                        true,
                        inProgressStatusId,
                        reviewStatusId,
                        doneStatusId
                )
        );
        githubWebhookService.simulateWebhook(workspace.id(), binding.id(), bob,
                new SimulateWebhookRequest("PUSH_COMMIT", issue1.issueKey(), null, "bob-dev"));
        githubWebhookService.simulateWebhook(workspace.id(), binding.id(), bob,
                new SimulateWebhookRequest("PR_OPEN", issue1.issueKey(),
                        "[" + issue1.issueKey() + "] 결제 타임아웃 지수 백오프 재시도 적용", "bob-dev"));

        // Seed Epic hierarchy, additional schedule bars, and 1-level @mention comment thread for immediate demo
        IssueSummaryResponse releaseEpic = issueService.createIssue(workspace.id(), project.id(), alice, new CreateIssueRequest(
                "[Epic] 2026 코어 플랫폼 안정화 및 관측성 고도화",
                "결제 타임아웃, 위키 계층 트리, 인증 보안을 묶어 관리하는 상위 에픽입니다.",
                IssueType.EPIC, IssuePriority.HIGH, inProgressStatusId, sprint1.id(), null, alice.userId(), 13
        ));
        issueService.updateIssue(workspace.id(), project.id(), releaseEpic.id(), alice, new UpdateIssueRequest(
                null, null, null, null, alice.userId(), 13, sprint1.id(),
                null, LocalDate.now().minusDays(4), LocalDate.now().plusDays(10), true
        ));
        taskEnhancementService.setIssueParent(workspace.id(), project.id(), issue1.id(), releaseEpic.id(), alice.userId());
        issueService.updateIssue(workspace.id(), project.id(), issue2.id(), bob, new UpdateIssueRequest(
                null, null, null, null, bob.userId(), issue2.storyPoints(), sprint1.id(),
                null, LocalDate.now().minusDays(2), LocalDate.now().plusDays(5), true
        ));

        IssueCommentResponse seedRootComment = issueService.addComment(workspace.id(), project.id(), issue1.id(), alice,
                new CreateCommentRequest(
                        "@" + bob.displayName() + " PR #101에서 백오프 상수 설정 리뷰 부탁드립니다.",
                        null,
                        false,
                        List.of(bob.userId())
                ));
        issueService.addComment(workspace.id(), project.id(), issue1.id(), bob,
                new CreateCommentRequest(
                        "@" + alice.displayName() + " 확인 완료했습니다! 재시도 3회/최대 2초로 반영했습니다.",
                        seedRootComment.id(),
                        false,
                        List.of(alice.userId())
                ));

        log.info("Demo seed data initialized for workspaceId={}", workspace.id());
    }

    private String buildDocJson(String paragraphText, String embedIssueKey) {
        String safeText = paragraphText.replace("\"", "\\\"");
        if (embedIssueKey == null) {
            return "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\""
                    + safeText + "\"}]}]}";
        }
        return "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\""
                + safeText + "\"}]},{\"type\":\"workIssueEmbed\",\"attrs\":{\"issueKey\":\""
                + embedIssueKey + "\",\"title\":\"" + embedIssueKey + "\"}}]}";
    }
}
