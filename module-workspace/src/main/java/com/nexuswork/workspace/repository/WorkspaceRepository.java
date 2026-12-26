package com.nexuswork.workspace.repository;

import com.nexuswork.workspace.domain.WorkspaceEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 엔티티 영속화 및 슬러그 중복 검증용 JPA 리포지토리.
 */
public interface WorkspaceRepository extends JpaRepository<WorkspaceEntity, Long> {

    boolean existsBySlug(String slug);

    Optional<WorkspaceEntity> findBySlug(String slug);
}
