package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.LabelEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 라벨 생성 및 조회를 담당하는 JPA 리포지토리.
 */
public interface LabelRepository extends JpaRepository<LabelEntity, Long> {

    boolean existsByProjectIdAndNameIgnoreCase(Long projectId, String name);

    List<LabelEntity> findByProjectIdOrderByNameAsc(Long projectId);

    Optional<LabelEntity> findByIdAndProjectId(Long id, Long projectId);
}
