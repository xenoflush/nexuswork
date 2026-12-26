package com.nexuswork.tracker.mapper;

import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueLabelMappingRow;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueRelationResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueTaskOverviewRow;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.MyTaskItemRow;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.SubtaskItemResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 서브태스크 진행률, 라벨 배치 조회, 블로킹 의존성 및 내 작업(My Tasks) 목록을 N+1 없이 조회하는 MyBatis 매퍼.
 */
@Mapper
public interface TaskEnhancementQueryMapper {

    List<IssueTaskOverviewRow> selectProjectTaskOverviews(@Param("projectId") Long projectId);

    List<IssueLabelMappingRow> selectLabelsByIssueIds(@Param("issueIds") List<Long> issueIds);

    List<SubtaskItemResponse> selectSubtasks(@Param("parentIssueId") Long parentIssueId);

    List<IssueRelationResponse> selectRelationsForIssue(@Param("issueId") Long issueId);

    List<MyTaskItemRow> selectMyOpenTasks(
            @Param("workspaceId") Long workspaceId,
            @Param("userId") Long userId
    );
}
