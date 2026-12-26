package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.IssueCommentEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈 댓글·대댓글 저장, 삭제 및 외부 연동 중복 조회를 담당하는 JPA 리포지토리.
 */
public interface IssueCommentRepository extends JpaRepository<IssueCommentEntity, Long> {

    Optional<IssueCommentEntity> findByIdAndIssueId(Long id, Long issueId);

    boolean existsByExternalSourceAndExternalCommentId(String externalSource, Long externalCommentId);
}
