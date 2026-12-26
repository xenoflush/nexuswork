package com.nexuswork.tracker.mapper;

import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentRow;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueWatcherResponse;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 보드·백로그 이슈, 댓글 스레드 및 워처 목록을 N+1 없이 단일 조인 쿼리로 조회하기 위한 MyBatis 매퍼.
 */
@Mapper
public interface IssueQueryMapper {

    List<IssueSummaryResponse> selectProjectIssues(
            @Param("projectId") Long projectId,
            @Param("sprintId") Long sprintId,
            @Param("backlogOnly") boolean backlogOnly,
            @Param("statusId") Long statusId,
            @Param("assigneeId") Long assigneeId,
            @Param("escapedKeyword") String escapedKeyword,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    IssueSummaryResponse selectIssueSummaryById(@Param("issueId") Long issueId);

    List<IssueSummaryResponse> selectIssuesByKeysInWorkspace(
            @Param("workspaceId") Long workspaceId,
            @Param("issueKeys") List<String> issueKeys
    );

    List<IssueCommentRow> selectCommentsByIssueId(@Param("issueId") Long issueId);

    IssueCommentRow selectCommentById(@Param("commentId") Long commentId);

    List<IssueWatcherResponse> selectWatchersByIssueId(@Param("issueId") Long issueId);
}
