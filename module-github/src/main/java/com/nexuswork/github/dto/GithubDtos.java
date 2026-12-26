package com.nexuswork.github.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub 연동 설정, 저장소 바인딩, 개발 현황 패널, Webhook 시뮬레이터 및 릴리즈 노트 DTO 모음.
 */
public final class GithubDtos {

    private GithubDtos() {
    }

    public record CreateIntegrationRequest(
            @NotBlank(message = "연동 이름은 필수입니다.")
            @Size(min = 2, max = 100)
            String name,

            @NotBlank(message = "GitHub 소유자(계정/조직)는 필수입니다.")
            @Size(min = 1, max = 100)
            String githubOwner,

            @NotBlank(message = "Personal Access Token은 필수입니다.")
            String accessToken,

            @NotBlank(message = "Webhook Secret은 필수입니다.")
            @Size(min = 8, max = 128, message = "Webhook Secret은 최소 8자 이상이어야 합니다.")
            String webhookSecret
    ) {
    }

    public record IntegrationResponse(
            Long id,
            Long workspaceId,
            String name,
            String githubOwner,
            String tokenMasked,
            String secretMasked,
            Instant createdAt
    ) {
    }

    public record BindRepoRequest(
            @NotNull(message = "연동 자격 증명 ID는 필수입니다.")
            Long integrationId,

            @NotNull(message = "대상 프로젝트 ID는 필수입니다.")
            Long projectId,

            @NotBlank(message = "저장소 전체 이름(owner/repo)은 필수입니다.")
            @Pattern(regexp = "^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$", message = "저장소는 owner/repo 형식이어야 합니다.")
            String repoFullName,

            @Size(max = 100)
            String defaultBranch,

            boolean autoTransition,
            Long inProgressStatusId,
            Long reviewStatusId,
            Long doneStatusId
    ) {
    }

    public record RepoBindingResponse(
            Long id,
            Long workspaceId,
            Long integrationId,
            Long projectId,
            String projectKey,
            String repoFullName,
            String defaultBranch,
            boolean autoTransition,
            Long inProgressStatusId,
            Long reviewStatusId,
            Long doneStatusId,
            String webhookEndpointPath,
            Instant createdAt
    ) {
    }

    public record CreateIssueBranchRequest(
            @NotNull(message = "저장소 바인딩 ID는 필수입니다.")
            Long repoBindingId,

            String baseBranch,
            String branchName,
            boolean createRemoteOnGithub
    ) {
    }

    public record BranchLinkResponse(
            Long id,
            Long repoBindingId,
            String repoFullName,
            String branchName,
            String htmlUrl,
            Instant createdAt
    ) {
    }

    public record CommitLinkResponse(
            Long id,
            Long repoBindingId,
            String repoFullName,
            String commitSha,
            String message,
            String authorName,
            String htmlUrl,
            Instant committedAt
    ) {
    }

    public record PullRequestResponse(
            Long id,
            Long repoBindingId,
            String repoFullName,
            int prNumber,
            String title,
            String state,
            boolean draft,
            boolean merged,
            String headBranch,
            String baseBranch,
            String authorLogin,
            String htmlUrl,
            String checkStatus,
            Instant updatedAt
    ) {
    }

    public record PrIssueSummaryRow(
            Long issueId,
            int prNumber,
            String title,
            String state,
            boolean merged,
            String htmlUrl
    ) {
    }

    public record IssueDevPanelResponse(
            Long issueId,
            List<BranchLinkResponse> branches,
            List<PullRequestResponse> pullRequests,
            List<CommitLinkResponse> commits
    ) {
    }

    public record WebhookProcessResult(
            boolean accepted,
            boolean duplicate,
            int linkedIssueCount,
            String summary
    ) {
    }

    public record SimulateWebhookRequest(
            @NotBlank(message = "이벤트 유형은 필수입니다.")
            String scenario,

            @NotBlank(message = "대상 이슈 키는 필수입니다.")
            String issueKey,

            String prTitle,
            String authorLogin,
            String commentBody
    ) {

        /**
         * Date: 2026-11-24
         * Author: Antigravity
         * Purpose: 기존 4인자 Webhook 시뮬레이션 요청 호출부와의 하위 호환성을 유지하는 보조 생성자.
         */
        public SimulateWebhookRequest(String scenario, String issueKey, String prTitle, String authorLogin) {
            this(scenario, issueKey, prTitle, authorLogin, null);
        }
    }

    public record GenerateReleaseNotesRequest(
            @NotNull(message = "대상 지식 스페이스 ID는 필수입니다.")
            Long spaceId,

            @NotNull(message = "대상 스프린트 ID는 필수입니다.")
            Long sprintId,

            String customTitle
    ) {
    }
}
