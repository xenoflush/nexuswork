package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.ProjectSequenceEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 동시 이슈 생성 시 중복 이슈 키를 차단하기 위해 비관적 행 잠금으로 시퀀스를 조회한다.
 */
public interface ProjectSequenceRepository extends JpaRepository<ProjectSequenceEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ProjectSequenceEntity s WHERE s.projectId = :projectId")
    Optional<ProjectSequenceEntity> findByProjectIdForUpdate(@Param("projectId") Long projectId);
}
