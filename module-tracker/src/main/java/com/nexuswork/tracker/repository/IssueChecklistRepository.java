package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.IssueChecklistEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈 체크리스트 항목 CRUD 및 정렬 조회를 담당하는 JPA 리포지토리.
 */
public interface IssueChecklistRepository extends JpaRepository<IssueChecklistEntity, Long> {

    List<IssueChecklistEntity> findByIssueIdOrderBySortOrderAscIdAsc(Long issueId);

    Optional<IssueChecklistEntity> findByIdAndIssueId(Long id, Long issueId);
}
