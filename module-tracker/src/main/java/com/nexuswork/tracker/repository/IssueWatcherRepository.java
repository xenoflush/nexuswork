package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.IssueWatcherEntity;
import com.nexuswork.tracker.domain.IssueWatcherId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈별 지켜보는 사람(Watcher) 등록·해제 및 알림 대상 조회를 담당하는 JPA 리포지토리.
 */
public interface IssueWatcherRepository extends JpaRepository<IssueWatcherEntity, IssueWatcherId> {

    List<IssueWatcherEntity> findByIdIssueId(Long issueId);
}
