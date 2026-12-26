package com.nexuswork.linksearch.repository;

import com.nexuswork.linksearch.domain.ActivityLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 통합 활동 감사 로그 기록용 JPA 리포지토리.
 */
public interface ActivityLogRepository extends JpaRepository<ActivityLogEntity, Long> {
}
