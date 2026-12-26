package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubCommitLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 커밋-이슈 연결 저장 및 중복 체크를 담당하는 JPA 리포지토리.
 */
public interface GithubCommitLinkRepository extends JpaRepository<GithubCommitLinkEntity, Long> {

    boolean existsByRepoBindingIdAndIssueIdAndCommitSha(Long repoBindingId, Long issueId, String commitSha);
}
