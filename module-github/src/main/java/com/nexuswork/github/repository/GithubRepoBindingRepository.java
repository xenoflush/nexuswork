package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubRepoBindingEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트-GitHub 저장소 바인딩 조회 및 중복 검증을 담당하는 JPA 리포지토리.
 */
public interface GithubRepoBindingRepository extends JpaRepository<GithubRepoBindingEntity, Long> {

    boolean existsByWorkspaceIdAndProjectIdAndRepoFullNameIgnoreCase(
            Long workspaceId,
            Long projectId,
            String repoFullName
    );

    Optional<GithubRepoBindingEntity> findByIdAndWorkspaceId(Long id, Long workspaceId);

    List<GithubRepoBindingEntity> findByWorkspaceIdOrderByIdAsc(Long workspaceId);
}
