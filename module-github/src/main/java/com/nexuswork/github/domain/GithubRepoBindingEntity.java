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
 * Purpose: 트래커 프로젝트와 GitHub 저장소를 1:N으로 연결하고 PR·브랜치 이벤트별 자동 상태 전이 매핑을 관리한다.
 */
@Getter
@Entity
@Table(
        name = "github_repo_binding",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_gh_repo_binding",
                columnNames = {"workspace_id", "project_id", "repo_full_name"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubRepoBindingEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "integration_id", nullable = false)
    private Long integrationId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "repo_full_name", nullable = false, length = 200)
    private String repoFullName;

    @Column(name = "default_branch", nullable = false, length = 100)
    private String defaultBranch;

    @Column(name = "auto_transition", nullable = false)
    private boolean autoTransition;

    @Column(name = "in_progress_status_id")
    private Long inProgressStatusId;

    @Column(name = "review_status_id")
    private Long reviewStatusId;

    @Column(name = "done_status_id")
    private Long doneStatusId;

    @Builder
    private GithubRepoBindingEntity(
            Long workspaceId,
            Long integrationId,
            Long projectId,
            String repoFullName,
            String defaultBranch,
            boolean autoTransition,
            Long inProgressStatusId,
            Long reviewStatusId,
            Long doneStatusId
    ) {
        this.workspaceId = workspaceId;
        this.integrationId = integrationId;
        this.projectId = projectId;
        this.repoFullName = repoFullName;
        this.defaultBranch = (defaultBranch != null && !defaultBranch.isBlank()) ? defaultBranch : "main";
        this.autoTransition = autoTransition;
        this.inProgressStatusId = inProgressStatusId;
        this.reviewStatusId = reviewStatusId;
        this.doneStatusId = doneStatusId;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 저장소 바인딩의 자동 상태 전이 활성 여부와 매핑 대상 상태 ID를 갱신한다.
     */
    public void updateAutomationRule(
            boolean enabled,
            Long inProgressStatusId,
            Long reviewStatusId,
            Long doneStatusId
    ) {
        autoTransition = enabled;
        this.inProgressStatusId = inProgressStatusId;
        this.reviewStatusId = reviewStatusId;
        this.doneStatusId = doneStatusId;
    }
}
