package com.nexuswork.github.mapper;

import com.nexuswork.github.dto.GithubDtos.BranchLinkResponse;
import com.nexuswork.github.dto.GithubDtos.CommitLinkResponse;
import com.nexuswork.github.dto.GithubDtos.PrIssueSummaryRow;
import com.nexuswork.github.dto.GithubDtos.PullRequestResponse;
import com.nexuswork.github.dto.GithubDtos.RepoBindingResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub 저장소 바인딩 및 이슈별 브랜치·커밋·PR 개발 현황을 단일 조인으로 조회하는 MyBatis 매퍼.
 */
@Mapper
public interface GithubQueryMapper {

    List<RepoBindingResponse> selectRepoBindingsByWorkspace(@Param("workspaceId") Long workspaceId);

    List<BranchLinkResponse> selectBranchesByIssueId(@Param("issueId") Long issueId);

    List<CommitLinkResponse> selectCommitsByIssueId(@Param("issueId") Long issueId);

    List<PullRequestResponse> selectPullRequestsByIssueId(@Param("issueId") Long issueId);

    List<PrIssueSummaryRow> selectPullRequestsByIssueIds(@Param("issueIds") List<Long> issueIds);
}
