package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubIntegrationEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub 연동 설정 조회·저장을 담당하는 JPA 리포지토리.
 */
public interface GithubIntegrationRepository extends JpaRepository<GithubIntegrationEntity, Long> {

    boolean existsByWorkspaceIdAndNameIgnoreCase(Long workspaceId, String name);

    List<GithubIntegrationEntity> findByWorkspaceIdOrderByIdAsc(Long workspaceId);

    Optional<GithubIntegrationEntity> findByIdAndWorkspaceId(Long id, Long workspaceId);
}
