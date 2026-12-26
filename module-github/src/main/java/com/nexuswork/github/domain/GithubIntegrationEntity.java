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
 * Purpose: AES-256-GCM으로 암호화된 GitHub PAT 및 Webhook Secret 자격 증명을 워크스페이스 단위로 관리한다.
 */
@Getter
@Entity
@Table(
        name = "github_integration",
        uniqueConstraints = @UniqueConstraint(name = "uk_gh_integration_name", columnNames = {"workspace_id", "name"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubIntegrationEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "github_owner", nullable = false, length = 100)
    private String githubOwner;

    @Column(name = "access_token_enc", nullable = false, columnDefinition = "TEXT")
    private String accessTokenEnc;

    @Column(name = "token_masked", nullable = false, length = 32)
    private String tokenMasked;

    @Column(name = "webhook_secret_enc", nullable = false, columnDefinition = "TEXT")
    private String webhookSecretEnc;

    @Column(name = "secret_masked", nullable = false, length = 32)
    private String secretMasked;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Builder
    private GithubIntegrationEntity(
            Long workspaceId,
            String name,
            String githubOwner,
            String accessTokenEnc,
            String tokenMasked,
            String webhookSecretEnc,
            String secretMasked,
            Long createdBy
    ) {
        this.workspaceId = workspaceId;
        this.name = name;
        this.githubOwner = githubOwner;
        this.accessTokenEnc = accessTokenEnc;
        this.tokenMasked = tokenMasked;
        this.webhookSecretEnc = webhookSecretEnc;
        this.secretMasked = secretMasked;
        this.createdBy = createdBy;
    }
}
