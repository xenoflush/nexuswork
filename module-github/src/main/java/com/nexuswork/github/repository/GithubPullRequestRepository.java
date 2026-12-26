package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubPullRequestEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 저장소 바인딩과 PR 번호 기준의 Pull Request 업서트를 지원하는 JPA 리포지토리.
 */
public interface GithubPullRequestRepository extends JpaRepository<GithubPullRequestEntity, Long> {

    Optional<GithubPullRequestEntity> findByRepoBindingIdAndPrNumber(Long repoBindingId, int prNumber);
}
