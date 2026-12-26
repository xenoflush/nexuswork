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
 * Purpose: 스마트 커밋 메시지에 매칭된 GitHub 커밋 이력을 이슈에 연결하는 엔티티.
 */
@Getter
@Entity
@Table(
        name = "github_commit_link",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_gh_commit",
                columnNames = {"repo_binding_id", "issue_id", "commit_sha"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubCommitLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "repo_binding_id", nullable = false)
    private Long repoBindingId;

    @Column(name = "issue_id", nullable = false)
    private Long issueId;

    @Column(name = "commit_sha", nullable = false, length = 64)
    private String commitSha;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "author_name", nullable = false, length = 120)
    private String authorName;

    @Column(name = "html_url", nullable = false, length = 500)
    private String htmlUrl;

    @Column(name = "committed_at", nullable = false)
    private Instant committedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private GithubCommitLinkEntity(
            Long workspaceId,
            Long repoBindingId,
            Long issueId,
            String commitSha,
            String message,
            String authorName,
            String htmlUrl,
            Instant committedAt
    ) {
        this.workspaceId = workspaceId;
        this.repoBindingId = repoBindingId;
        this.issueId = issueId;
        this.commitSha = commitSha;
        this.message = message;
        this.authorName = authorName;
        this.htmlUrl = htmlUrl;
        this.committedAt = committedAt != null ? committedAt : Instant.now();
        this.createdAt = Instant.now();
    }
}
