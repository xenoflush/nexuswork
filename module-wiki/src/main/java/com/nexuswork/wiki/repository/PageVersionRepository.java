package com.nexuswork.wiki.repository;

import com.nexuswork.wiki.domain.PageVersionEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 페이지 버전 스냅샷 생성 및 특정 버전 복원 조회를 담당하는 JPA 리포지토리.
 */
public interface PageVersionRepository extends JpaRepository<PageVersionEntity, Long> {

    Optional<PageVersionEntity> findByPageIdAndVersionNo(Long pageId, int versionNo);
}
