package com.nexuswork.wiki.repository;

import com.nexuswork.wiki.domain.PagePermissionEntity;
import com.nexuswork.wiki.domain.PagePermissionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 위키 페이지 단위 ACL 제한 규칙을 저장·갱신하는 JPA 리포지토리.
 */
public interface PagePermissionRepository extends JpaRepository<PagePermissionEntity, Long> {

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("DELETE FROM PagePermissionEntity p WHERE p.pageId = :pageId AND p.permissionType = :permissionType")
    void deleteByPageIdAndPermissionType(
            @Param("pageId") Long pageId,
            @Param("permissionType") PagePermissionType permissionType
    );
}
