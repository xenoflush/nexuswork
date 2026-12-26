package com.nexuswork.tracker.repository;

import com.nexuswork.tracker.domain.IssueLabelEntity;
import com.nexuswork.tracker.domain.IssueLabelId;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈-라벨 다대다 매핑 영속화를 담당하는 JPA 리포지토리.
 */
public interface IssueLabelRepository extends JpaRepository<IssueLabelEntity, IssueLabelId> {
}
