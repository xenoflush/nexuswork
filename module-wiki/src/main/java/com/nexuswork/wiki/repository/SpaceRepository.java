package com.nexuswork.wiki.repository;

import com.nexuswork.wiki.domain.SpaceEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 지식 스페이스 저장 및 워크스페이스별 조회를 담당하는 JPA 리포지토리.
 */
public interface SpaceRepository extends JpaRepository<SpaceEntity, Long> {

    boolean existsByWorkspaceIdAndSpaceKey(Long workspaceId, String spaceKey);

    List<SpaceEntity> findByWorkspaceIdOrderByIdAsc(Long workspaceId);

    Optional<SpaceEntity> findByIdAndWorkspaceId(Long id, Long workspaceId);
}
