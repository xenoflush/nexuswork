package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.IssueRelationEntity;
import com.nexuswork.tracker.domain.IssueRelationType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈 간 의존·블로킹 관계 저장 및 순환 검증용 엣지 목록 조회를 담당하는 JPA 리포지토리.
 */
public interface IssueRelationRepository extends JpaRepository<IssueRelationEntity, Long> {

    List<IssueRelationEntity> findByProjectIdAndRelationType(Long projectId, IssueRelationType relationType);

    boolean existsBySourceIssueIdAndTargetIssueIdAndRelationType(
            Long sourceIssueId,
            Long targetIssueId,
            IssueRelationType relationType
    );

    Optional<IssueRelationEntity> findByIdAndProjectId(Long id, Long projectId);
}
