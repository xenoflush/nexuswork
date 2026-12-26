package com.nexuswork.tracker.mapper;

import com.nexuswork.tracker.dto.DashboardDtos.BlockerEdgeRow;
import com.nexuswork.tracker.dto.DashboardDtos.DashboardIssueRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 대시보드 통계 및 WBS Gantt-Chart용 이슈·의존성 데이터를 단일 조인 및 배치 쿼리로 조회하는 MyBatis 매퍼.
 */
@Mapper
public interface DashboardQueryMapper {

    List<DashboardIssueRow> selectWorkspaceDashboardIssues(
            @Param("workspaceId") Long workspaceId,
            @Param("projectId") Long projectId,
            @Param("userId") Long userId
    );

    List<BlockerEdgeRow> selectBlockingEdgesByIssueIds(@Param("issueIds") List<Long> issueIds);
}
