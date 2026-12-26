package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubBranchLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 브랜치-이슈 연결 저장 및 중복 체크를 담당하는 JPA 리포지토리.
 */
public interface GithubBranchLinkRepository extends JpaRepository<GithubBranchLinkEntity, Long> {

    boolean existsByRepoBindingIdAndBranchName(Long repoBindingId, String branchName);
}
