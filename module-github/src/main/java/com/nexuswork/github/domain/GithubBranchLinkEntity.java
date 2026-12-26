package com.nexuswork.github.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈와 연결된 GitHub 작업 브랜치를 추적하는 엔티티.
 */
@Getter
@Entity
@Table(
        name = "github_branch_link",
        uniqueConstraints = @UniqueConstraint(name = "uk_gh_branch", columnNames = {"repo_binding_id", "branch_name"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubBranchLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "repo_binding_id", nullable = false)
    private Long repoBindingId;

    @Column(name = "issue_id", nullable = false)
    private Long issueId;

    @Column(name = "branch_name", nullable = false, length = 200)
    private String branchName;

    @Column(name = "html_url", nullable = false, length = 500)
    private String htmlUrl;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private GithubBranchLinkEntity(
            Long workspaceId,
            Long repoBindingId,
            Long issueId,
            String branchName,
            String htmlUrl,
            Long createdBy
    ) {
        this.workspaceId = workspaceId;
        this.repoBindingId = repoBindingId;
        this.issueId = issueId;
        this.branchName = branchName;
        this.htmlUrl = htmlUrl;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }
}
