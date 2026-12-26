package com.nexuswork.linksearch.mapper;

import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.dto.LinkSearchDtos.ActivityLogResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.AttachmentResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.BacklinkPageResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.UnifiedSearchResultResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 백링크, 권한 필터링 통합 검색(pg_trgm / LIKE), 첨부파일 및 활동 로그 조회용 MyBatis 매퍼.
 */
@Mapper
public interface LinkSearchQueryMapper {

    List<BacklinkPageResponse> selectBacklinkPagesForIssue(
            @Param("workspaceId") Long workspaceId,
            @Param("issueId") Long issueId,
            @Param("userId") Long userId
    );

    List<UnifiedSearchResultResponse> searchUnified(
            @Param("workspaceId") Long workspaceId,
            @Param("userId") Long userId,
            @Param("escapedKeyword") String escapedKeyword,
            @Param("limit") int limit
    );

    List<AttachmentResponse> selectAttachmentsByEntity(
            @Param("workspaceId") Long workspaceId,
            @Param("entityType") EntityType entityType,
            @Param("entityId") Long entityId
    );

    List<ActivityLogResponse> selectRecentActivities(
            @Param("workspaceId") Long workspaceId,
            @Param("userId") Long userId,
            @Param("limit") int limit
    );
}
