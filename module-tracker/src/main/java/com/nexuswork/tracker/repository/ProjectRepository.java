package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.ProjectEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 트래커 프로젝트 엔티티 저장 및 워크스페이스별 조회를 담당하는 JPA 리포지토리.
 */
public interface ProjectRepository extends JpaRepository<ProjectEntity, Long> {

    boolean existsByWorkspaceIdAndProjectKey(Long workspaceId, String projectKey);

    List<ProjectEntity> findByWorkspaceIdOrderByIdAsc(Long workspaceId);

    Optional<ProjectEntity> findByIdAndWorkspaceId(Long id, Long workspaceId);
}
