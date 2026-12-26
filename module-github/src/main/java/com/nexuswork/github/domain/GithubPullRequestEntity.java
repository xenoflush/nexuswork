package com.nexuswork.github.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub Pull Request의 최신 상태, 머지 여부, CI 체크 결과를 보관하는 엔티티.
 */
@Getter
@Entity
@Table(
        name = "github_pull_request",
        uniqueConstraints = @UniqueConstraint(name = "uk_gh_pr", columnNames = {"repo_binding_id", "pr_number"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubPullRequestEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "repo_binding_id", nullable = false)
    private Long repoBindingId;

    @Column(name = "pr_number", nullable = false)
    private int prNumber;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(nullable = false, length = 24)
    private String state;

    @Column(nullable = false)
    private boolean draft;

    @Column(nullable = false)
    private boolean merged;

    @Column(name = "head_branch", nullable = false, length = 200)
    private String headBranch;

    @Column(name = "base_branch", nullable = false, length = 200)
    private String baseBranch;

    @Column(name = "author_login", nullable = false, length = 100)
    private String authorLogin;

    @Column(name = "html_url", nullable = false, length = 500)
    private String htmlUrl;

    @Column(name = "check_status", nullable = false, length = 32)
    private String checkStatus;

    @Builder
    private GithubPullRequestEntity(
            Long workspaceId,
            Long repoBindingId,
            int prNumber,
            String title,
            String state,
            boolean draft,
            boolean merged,
            String headBranch,
            String baseBranch,
            String authorLogin,
            String htmlUrl,
            String checkStatus
    ) {
        this.workspaceId = workspaceId;
        this.repoBindingId = repoBindingId;
        this.prNumber = prNumber;
        this.title = title;
        this.state = state;
        this.draft = draft;
        this.merged = merged;
        this.headBranch = headBranch;
        this.baseBranch = baseBranch;
        this.authorLogin = authorLogin;
        this.htmlUrl = htmlUrl;
        this.checkStatus = checkStatus != null ? checkStatus : "UNKNOWN";
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: Webhook 수신 시 기존 PR의 제목, 상태, 머지 여부를 최신으로 동기화한다.
     */
    public void syncFromWebhook(String newTitle, String newState, boolean isDraft, boolean isMerged, String url) {
        title = newTitle;
        state = newState;
        draft = isDraft;
        merged = isMerged;
        if (url != null && !url.isBlank()) {
            htmlUrl = url;
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: Check Suite 이벤트 수신 시 CI 점검 상태를 갱신한다.
     */
    public void updateCheckStatus(String status) {
        checkStatus = status;
    }
}
