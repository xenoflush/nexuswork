package com.nexuswork.wiki.repository;

import com.nexuswork.wiki.domain.PageEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 저장·조회 및 형제 페이지 중 최대 LexoRank 조회를 담당하는 JPA 리포지토리.
 */
public interface PageRepository extends JpaRepository<PageEntity, Long> {

    Optional<PageEntity> findByIdAndSpaceIdAndArchivedFalse(Long id, Long spaceId);

    Optional<PageEntity> findByIdAndWorkspaceIdAndArchivedFalse(Long id, Long workspaceId);

    List<PageEntity> findBySpaceIdAndParentIdAndArchivedFalseOrderByRankKeyAscIdAsc(Long spaceId, Long parentId);

    List<PageEntity> findByIdIn(Collection<Long> ids);

    @Query("SELECT MAX(p.rankKey) FROM PageEntity p WHERE p.spaceId = :spaceId "
            + "AND ((:parentId IS NULL AND p.parentId IS NULL) OR p.parentId = :parentId) "
            + "AND p.archived = false")
    Optional<String> findMaxSiblingRankKey(@Param("spaceId") Long spaceId, @Param("parentId") Long parentId);
}
