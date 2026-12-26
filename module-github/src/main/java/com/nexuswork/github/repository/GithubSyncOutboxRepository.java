package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubSyncOutboxEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 비동기 GitHub 아웃바운드 재시도 큐 조회 및 저장을 담당하는 JPA 리포지토리.
 */
public interface GithubSyncOutboxRepository extends JpaRepository<GithubSyncOutboxEntity, Long> {

    List<GithubSyncOutboxEntity> findTop20ByStatusOrderByIdAsc(String status);
}
