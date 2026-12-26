package com.nexuswork.wiki.repository;

import com.nexuswork.wiki.domain.PageDraftEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 사용자별 자동 임시저장 초안 조회·저장을 담당하는 JPA 리포지토리.
 */
public interface PageDraftRepository extends JpaRepository<PageDraftEntity, Long> {

    Optional<PageDraftEntity> findByPageIdAndUserId(Long pageId, Long userId);

    void deleteByPageIdAndUserId(Long pageId, Long userId);
}
