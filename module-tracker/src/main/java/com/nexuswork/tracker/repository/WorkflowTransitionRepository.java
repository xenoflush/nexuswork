package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.WorkflowTransitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 워크플로우에서 두 상태 간 허용된 전이 규칙 존재 여부를 검증하는 JPA 리포지토리.
 */
public interface WorkflowTransitionRepository extends JpaRepository<WorkflowTransitionEntity, Long> {

    boolean existsByProjectIdAndFromStatusIdAndToStatusId(Long projectId, Long fromStatusId, Long toStatusId);
}
