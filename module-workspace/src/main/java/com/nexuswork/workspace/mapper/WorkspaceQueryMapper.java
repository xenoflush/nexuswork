package com.nexuswork.workspace.mapper;

import com.nexuswork.workspace.dto.WorkspaceMemberResponse;
import com.nexuswork.workspace.dto.WorkspaceSummaryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: N+1 없이 워크스페이스 및 멤버 목록을 단일 조인 쿼리로 조회하기 위한 MyBatis 매퍼.
 */
@Mapper
public interface WorkspaceQueryMapper {

    List<WorkspaceSummaryResponse> selectWorkspacesByUserId(@Param("userId") Long userId);

    List<WorkspaceMemberResponse> selectMembersByWorkspaceId(@Param("workspaceId") Long workspaceId);
}
