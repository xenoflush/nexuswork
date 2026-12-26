package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트별 커스텀 워크플로우 상태 목록을 조회·관리하는 JPA 리포지토리.
 */
public interface WorkflowStatusRepository extends JpaRepository<WorkflowStatusEntity, Long> {

    List<WorkflowStatusEntity> findByProjectIdOrderBySortOrderAscIdAsc(Long projectId);

    List<WorkflowStatusEntity> findByProjectIdInOrderBySortOrderAscIdAsc(Collection<Long> projectIds);

    Optional<WorkflowStatusEntity> findByIdAndProjectId(Long id, Long projectId);
}
