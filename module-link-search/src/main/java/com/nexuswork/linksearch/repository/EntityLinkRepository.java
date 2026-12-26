package com.nexuswork.linksearch.repository;

import com.nexuswork.linksearch.domain.EntityLinkEntity;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.domain.LinkType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 양방향 링크 그래프 저장 및 페이지 변경/삭제 시 자동 링크 동기화를 수행하는 JPA 리포지토리.
 */
public interface EntityLinkRepository extends JpaRepository<EntityLinkEntity, Long> {

    List<EntityLinkEntity> findBySourceTypeAndSourceId(EntityType sourceType, Long sourceId);

    boolean existsBySourceTypeAndSourceIdAndTargetTypeAndTargetIdAndLinkType(
            EntityType sourceType,
            Long sourceId,
            EntityType targetType,
            Long targetId,
            LinkType linkType
    );

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("DELETE FROM EntityLinkEntity l WHERE l.sourceType = :sourceType AND l.sourceId = :sourceId AND l.linkType = :linkType")
    void deleteBySourceAndLinkType(
            @Param("sourceType") EntityType sourceType,
            @Param("sourceId") Long sourceId,
            @Param("linkType") LinkType linkType
    );

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("DELETE FROM EntityLinkEntity l WHERE (l.sourceType = :entityType AND l.sourceId = :entityId) "
            + "OR (l.targetType = :entityType AND l.targetId = :entityId)")
    void deleteAllTouchingEntity(
            @Param("entityType") EntityType entityType,
            @Param("entityId") Long entityId
    );
}
