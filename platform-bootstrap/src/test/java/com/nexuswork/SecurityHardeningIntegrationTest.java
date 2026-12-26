package com.nexuswork;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.github.client.RestClientGithubApiClient;
import com.nexuswork.github.dto.GithubDtos.BindRepoRequest;
import com.nexuswork.github.dto.GithubDtos.CreateIntegrationRequest;
import com.nexuswork.github.dto.GithubDtos.IntegrationResponse;
import com.nexuswork.github.service.GithubService;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ActivityLogResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.AttachmentResponse;
import com.nexuswork.linksearch.service.AttachmentService;
import com.nexuswork.linksearch.service.EntityLinkService;
import com.nexuswork.linksearch.service.PresenceService;
import com.nexuswork.linksearch.service.UnifiedSearchService;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.CreateProjectRequest;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.dto.ProjectResponse;
import com.nexuswork.tracker.service.DashboardService;
import com.nexuswork.tracker.service.IssueService;
import com.nexuswork.tracker.service.ProjectService;
import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.dto.PageDtos.CreatePageRequest;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
import com.nexuswork.wiki.dto.PageDtos.UpdatePagePermissionsRequest;
import com.nexuswork.wiki.dto.SpaceDtos.CreateSpaceRequest;
import com.nexuswork.wiki.dto.SpaceDtos.SpaceResponse;
import com.nexuswork.wiki.service.PageService;
import com.nexuswork.wiki.service.SpaceService;
import com.nexuswork.workspace.dto.AddWorkspaceMemberRequest;
import com.nexuswork.workspace.dto.AuthResponse;
import com.nexuswork.workspace.dto.ChangePasswordRequest;
import com.nexuswork.workspace.dto.CreateWorkspaceRequest;
import com.nexuswork.workspace.dto.LoginRequest;
import com.nexuswork.workspace.dto.RegisterRequest;
import com.nexuswork.workspace.dto.WorkspaceSummaryResponse;
import com.nexuswork.workspace.service.AuthService;
import com.nexuswork.workspace.service.WorkspaceService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;

/**
 * Date: 2026-12-26
 * Author: JaeHwan
 * Purpose: Refresh Token Rotation·재사용 탐지, 로그아웃·비밀번호 변경, IDOR/활동로그 ACL 격리,
 * 첨부파일 Magic Byte·삭제 권한, GitHub 경로 검증, 이슈 소프트 삭제 및 멤버 제거 보안을 통합 검증한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class SecurityHardeningIntegrationTest {

    private final AuthService authService;
    private final WorkspaceService workspaceService;
    private final ProjectService projectService;
    private final IssueService issueService;
    private final DashboardService dashboardService;
    private final SpaceService spaceService;
    private final PageService pageService;
    private final EntityLinkService entityLinkService;
    private final UnifiedSearchService unifiedSearchService;
    private final AttachmentService attachmentService;
    private final PresenceService presenceService;
    private final GithubService githubService;
    private final RestClientGithubApiClient githubApiClient;

    SecurityHardeningIntegrationTest(
            AuthService authService,
            WorkspaceService workspaceService,
            ProjectService projectService,
            IssueService issueService,
            DashboardService dashboardService,
            SpaceService spaceService,
            PageService pageService,
            EntityLinkService entityLinkService,
            UnifiedSearchService unifiedSearchService,
            AttachmentService attachmentService,
            PresenceService presenceService,
            GithubService githubService,
            RestClientGithubApiClient githubApiClient
    ) {
        this.authService = authService;
        this.workspaceService = workspaceService;
        this.projectService = projectService;
        this.issueService = issueService;
        this.dashboardService = dashboardService;
        this.spaceService = spaceService;
        this.pageService = pageService;
        this.entityLinkService = entityLinkService;
        this.unifiedSearchService = unifiedSearchService;
        this.attachmentService = attachmentService;
        this.presenceService = presenceService;
        this.githubService = githubService;
        this.githubApiClient = githubApiClient;
    }

    @Test
    void refreshRotation_reuseDetection_logout_andPasswordChange_revokeSessions() {
        AuthResponse registered = authService.register(
                new RegisterRequest("sec-rot@nexuswork.local", "password123", "RotUser")
        );
        String firstRefresh = registered.refreshToken();

        AuthResponse rotated = authService.refresh(firstRefresh);
        String secondRefresh = rotated.refreshToken();
        assertThat(secondRefresh).isNotEqualTo(firstRefresh);

        // Reusing already-rotated refresh token must revoke all active sessions for the user.
        assertThatThrownBy(() -> authService.refresh(firstRefresh))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);

        assertThatThrownBy(() -> authService.refresh(secondRefresh))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);

        AuthResponse relogin = authService.login(new LoginRequest("sec-rot@nexuswork.local", "password123"));
        authService.logout(relogin.user().id(), relogin.refreshToken());
        assertThatThrownBy(() -> authService.refresh(relogin.refreshToken()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);

        AuthResponse beforePwd = authService.login(new LoginRequest("sec-rot@nexuswork.local", "password123"));
        authService.changePassword(beforePwd.user().id(), new ChangePasswordRequest("password123", "newPass456"));
        assertThatThrownBy(() -> authService.refresh(beforePwd.refreshToken()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThatThrownBy(() -> authService.login(new LoginRequest("sec-rot@nexuswork.local", "password123")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);

        AuthResponse afterPwd = authService.login(new LoginRequest("sec-rot@nexuswork.local", "newPass456"));
        assertThat(afterPwd.accessToken()).isNotBlank();
    }

    @Test
    void activityLogAcl_andLeavePageIdor_areStrictlyEnforced() {
        AuthResponse ownerAuth = authService.register(
                new RegisterRequest("acl-owner@nexuswork.local", "password123", "Owner")
        );
        AuthResponse memberAuth = authService.register(
                new RegisterRequest("acl-member@nexuswork.local", "password123", "Member")
        );
        AuthResponse outsiderAuth = authService.register(
                new RegisterRequest("acl-out@nexuswork.local", "password123", "Outsider")
        );

        AuthenticatedUser owner = new AuthenticatedUser(
                ownerAuth.user().id(), ownerAuth.user().email(), ownerAuth.user().displayName()
        );
        WorkspaceSummaryResponse ws = workspaceService.createWorkspace(
                owner.userId(), new CreateWorkspaceRequest("sec-acl-ws", "ACL WS", null)
        );
        workspaceService.addMember(
                ws.id(), owner.userId(), new AddWorkspaceMemberRequest(memberAuth.user().email(), WorkspaceRole.MEMBER)
        );

        SpaceResponse space = spaceService.createSpace(
                ws.id(), owner.userId(), new CreateSpaceRequest("SEC", "Secret Space", null)
        );
        PageDetailResponse secretPage = pageService.createPage(
                ws.id(), space.id(), owner, new CreatePageRequest(null, "기밀 보상안 문서", null)
        );
        pageService.updatePermissions(
                ws.id(),
                secretPage.id(),
                owner.userId(),
                new UpdatePagePermissionsRequest(PagePermissionType.VIEW, List.of(owner.userId()))
        );

        List<ActivityLogResponse> ownerActivities = entityLinkService.listRecentActivities(ws.id(), owner.userId(), 20);
        List<ActivityLogResponse> memberActivities = entityLinkService.listRecentActivities(ws.id(), memberAuth.user().id(), 20);

        assertThat(ownerActivities).anyMatch(a -> "기밀 보상안 문서".equals(a.entityLabel()));
        assertThat(memberActivities).noneMatch(a -> "기밀 보상안 문서".equals(a.entityLabel()));

        assertThatThrownBy(() -> presenceService.leavePage(ws.id(), secretPage.id(), outsiderAuth.user().id()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        assertThatThrownBy(() -> presenceService.leavePage(ws.id(), secretPage.id(), memberAuth.user().id()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void attachmentMagicBytes_andDeleteAuthorization_blockAbuse() {
        AuthResponse adminAuth = authService.register(
                new RegisterRequest("att-sec-admin@nexuswork.local", "password123", "AttAdmin")
        );
        AuthResponse uploaderAuth = authService.register(
                new RegisterRequest("att-sec-up@nexuswork.local", "password123", "AttUp")
        );
        AuthResponse otherMemberAuth = authService.register(
                new RegisterRequest("att-sec-other@nexuswork.local", "password123", "AttOther")
        );

        AuthenticatedUser uploader = new AuthenticatedUser(
                uploaderAuth.user().id(), uploaderAuth.user().email(), uploaderAuth.user().displayName()
        );
        WorkspaceSummaryResponse ws = workspaceService.createWorkspace(
                adminAuth.user().id(), new CreateWorkspaceRequest("sec-att-ws", "Att WS", null)
        );
        workspaceService.addMember(
                ws.id(), adminAuth.user().id(), new AddWorkspaceMemberRequest(uploaderAuth.user().email(), WorkspaceRole.MEMBER)
        );
        workspaceService.addMember(
                ws.id(), adminAuth.user().id(), new AddWorkspaceMemberRequest(otherMemberAuth.user().email(), WorkspaceRole.MEMBER)
        );
        ProjectResponse project = projectService.createProject(
                ws.id(), adminAuth.user().id(), new CreateProjectRequest("ATT", "Att Proj", null)
        );
        IssueSummaryResponse issue = issueService.createIssue(
                ws.id(), project.id(), uploader,
                new CreateIssueRequest("첨부 검증", null, IssueType.TASK, IssuePriority.MEDIUM, null, null, null, null, null)
        );

        MockMultipartFile spoofedPng = new MockMultipartFile(
                "file", "fake.png", "image/png", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> attachmentService.upload(
                ws.id(), EntityType.ISSUE, issue.id(), uploader.userId(), uploader.displayName(), spoofedPng
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_FILE);

        byte[] validPngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        MockMultipartFile validPng = new MockMultipartFile("file", "real.png", "image/png", validPngHeader);
        AttachmentResponse uploaded = attachmentService.upload(
                ws.id(), EntityType.ISSUE, issue.id(), uploader.userId(), uploader.displayName(), validPng
        );

        assertThatThrownBy(() -> attachmentService.deleteAttachment(ws.id(), uploaded.id(), otherMemberAuth.user().id()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        attachmentService.deleteAttachment(ws.id(), uploaded.id(), adminAuth.user().id());
        assertThat(attachmentService.listByEntity(ws.id(), EntityType.ISSUE, issue.id(), uploader.userId())).isEmpty();
    }

    @Test
    void githubPathValidation_issueSoftDelete_andMemberRemoval_workSafely() {
        AuthResponse adminAuth = authService.register(
                new RegisterRequest("life-admin@nexuswork.local", "password123", "LifeAdmin")
        );
        AuthResponse reporterAuth = authService.register(
                new RegisterRequest("life-rep@nexuswork.local", "password123", "LifeRep")
        );
        AuthResponse otherAuth = authService.register(
                new RegisterRequest("life-other@nexuswork.local", "password123", "LifeOther")
        );

        AuthenticatedUser admin = new AuthenticatedUser(
                adminAuth.user().id(), adminAuth.user().email(), adminAuth.user().displayName()
        );
        AuthenticatedUser reporter = new AuthenticatedUser(
                reporterAuth.user().id(), reporterAuth.user().email(), reporterAuth.user().displayName()
        );
        AuthenticatedUser other = new AuthenticatedUser(
                otherAuth.user().id(), otherAuth.user().email(), otherAuth.user().displayName()
        );

        WorkspaceSummaryResponse ws = workspaceService.createWorkspace(
                admin.userId(), new CreateWorkspaceRequest("sec-life-ws", "Life WS", null)
        );
        workspaceService.addMember(
                ws.id(), admin.userId(), new AddWorkspaceMemberRequest(reporter.email(), WorkspaceRole.MEMBER)
        );
        workspaceService.addMember(
                ws.id(), admin.userId(), new AddWorkspaceMemberRequest(other.email(), WorkspaceRole.MEMBER)
        );

        ProjectResponse project = projectService.createProject(
                ws.id(), admin.userId(), new CreateProjectRequest("LIF", "Life Proj", null)
        );
        IntegrationResponse integration = githubService.createIntegration(
                ws.id(), admin.userId(),
                new CreateIntegrationRequest("SecGH", "nexus-org", "ghp_test_token_1234", "webhook-secret-1234")
        );

        assertThatThrownBy(() -> githubService.bindRepository(
                ws.id(), admin.userId(),
                new BindRepoRequest(integration.id(), project.id(), "../evil/repo", "main", false, null, null, null)
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        assertThatThrownBy(() -> githubApiClient.verifyRepositoryAndGetDefaultBranch("token", "owner/repo/extra"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        IssueSummaryResponse issue = issueService.createIssue(
                ws.id(), project.id(), reporter,
                new CreateIssueRequest("보관 대상 이슈", "설명", IssueType.TASK, IssuePriority.MEDIUM, null, null, null, null, null)
        );

        assertThatThrownBy(() -> issueService.archiveIssue(ws.id(), project.id(), issue.id(), other))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        issueService.archiveIssue(ws.id(), project.id(), issue.id(), reporter);
        assertThatThrownBy(() -> issueService.getIssueByKey(ws.id(), issue.issueKey(), admin.userId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(issueService.listIssues(ws.id(), project.id(), admin.userId(), null, false, null, null, null, 50, 0))
                .noneMatch(i -> i.id().equals(issue.id()));
        assertThat(dashboardService.getDashboard(ws.id(), project.id(), admin.userId()).totalCount()).isZero();
        assertThat(unifiedSearchService.search(ws.id(), admin.userId(), "보관 대상", 20)).isEmpty();

        assertThatThrownBy(() -> workspaceService.removeMember(ws.id(), admin.userId(), admin.userId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        assertThatThrownBy(() -> workspaceService.removeMember(ws.id(), reporter.userId(), other.userId()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        workspaceService.removeMember(ws.id(), admin.userId(), other.userId());
        assertThat(workspaceService.getMembers(ws.id(), admin.userId()))
                .noneMatch(m -> m.userId().equals(other.userId()));
    }
}
