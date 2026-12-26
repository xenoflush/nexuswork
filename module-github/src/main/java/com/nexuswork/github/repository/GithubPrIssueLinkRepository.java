package com.nexuswork.github.repository;

import com.nexuswork.github.domain.GithubPrIssueLinkEntity;
import com.nexuswork.github.domain.GithubPrIssueLinkId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: PR-이슈 다대다 연결 저장 및 PR 기준 연결 이슈 조회를 담당하는 JPA 리포지토리.
 */
public interface GithubPrIssueLinkRepository extends JpaRepository<GithubPrIssueLinkEntity, GithubPrIssueLinkId> {

    List<GithubPrIssueLinkEntity> findByIdPrId(Long prId);
}
