package com.nexuswork.wiki.repository;

import com.nexuswork.wiki.domain.PageClosureEntity;
import com.nexuswork.wiki.domain.PageClosureId;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 클로저 테이블 조상·자손 관계 조회, 사이클 탐지 및 서브트리 재연결 삭제를 처리한다.
 */
public interface PageClosureRepository extends JpaRepository<PageClosureEntity, PageClosureId> {

    List<PageClosureEntity> findByIdDescendantIdOrderByDepthAsc(Long descendantId);

    List<PageClosureEntity> findByIdAncestorIdOrderByDepthAsc(Long ancestorId);

    boolean existsByIdAncestorIdAndIdDescendantId(Long ancestorId, Long descendantId);

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("DELETE FROM PageClosureEntity c WHERE c.id.ancestorId IN :ancestorIds AND c.id.descendantId IN :descendantIds")
    void deleteByAncestorIdsAndDescendantIds(
            @Param("ancestorIds") Collection<Long> ancestorIds,
            @Param("descendantIds") Collection<Long> descendantIds
    );
}
