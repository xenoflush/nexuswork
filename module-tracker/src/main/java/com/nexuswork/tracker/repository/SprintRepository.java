package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.SprintEntity;
import com.nexuswork.tracker.domain.SprintState;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트별 스프린트 조회 및 활성 스프린트 중복 검증용 JPA 리포지토리.
 */
public interface SprintRepository extends JpaRepository<SprintEntity, Long> {

    List<SprintEntity> findByProjectIdOrderByIdDesc(Long projectId);

    Optional<SprintEntity> findByIdAndProjectId(Long id, Long projectId);

    boolean existsByProjectIdAndState(Long projectId, SprintState state);
}
