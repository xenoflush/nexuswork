package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.IssueEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈 CRUD, 프로젝트 내 최고/최저 LexoRank 조회 및 스프린트 이관 대상 조회를 담당하는 JPA 리포지토리.
 */
public interface IssueRepository extends JpaRepository<IssueEntity, Long> {

    Optional<IssueEntity> findByIdAndProjectId(Long id, Long projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM IssueEntity i WHERE i.id = :id AND i.workspaceId = :workspaceId")
    Optional<IssueEntity> findByIdAndWorkspaceIdForUpdate(
            @Param("id") Long id,
            @Param("workspaceId") Long workspaceId
    );

    Optional<IssueEntity> findByWorkspaceIdAndIssueKey(Long workspaceId, String issueKey);

    List<IssueEntity> findByWorkspaceIdAndIssueKeyIn(Long workspaceId, Collection<String> issueKeys);

    List<IssueEntity> findByProjectIdOrderByRankKeyAscIdAsc(Long projectId);

    List<IssueEntity> findByProjectIdAndSprintId(Long projectId, Long sprintId);

    @Query("SELECT MAX(i.rankKey) FROM IssueEntity i WHERE i.projectId = :projectId")
    Optional<String> findMaxRankKeyByProjectId(@Param("projectId") Long projectId);
}
