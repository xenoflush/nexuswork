package com.nexuswork.wiki.mapper;

import com.nexuswork.wiki.domain.PagePermissionType;
import com.nexuswork.wiki.dto.PageDtos.PageBreadcrumbResponse;
import com.nexuswork.wiki.dto.PageDtos.PageDetailResponse;
import com.nexuswork.wiki.dto.PageDtos.PagePermissionResponse;
import com.nexuswork.wiki.dto.PageDtos.PageTreeItemResponse;
import com.nexuswork.wiki.dto.PageDtos.PageVersionResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: Closure Table 기반 페이지 트리·브레드크럼·상속 ACL 검증 및 버전 이력 조회를 수행하는 MyBatis 매퍼.
 */
@Mapper
public interface PageQueryMapper {

    List<PageTreeItemResponse> selectVisibleTreeBySpaceId(
            @Param("spaceId") Long spaceId,
            @Param("userId") Long userId
    );

    int countBlockedAncestors(
            @Param("pageId") Long pageId,
            @Param("userId") Long userId,
            @Param("permissionType") PagePermissionType permissionType
    );

    List<PageBreadcrumbResponse> selectBreadcrumbs(@Param("pageId") Long pageId);

    PageDetailResponse selectPageDetail(@Param("pageId") Long pageId);

    List<PageVersionResponse> selectPageVersions(@Param("pageId") Long pageId);

    List<PagePermissionResponse> selectPagePermissions(@Param("pageId") Long pageId);
}
