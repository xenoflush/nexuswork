package com.nexuswork.linksearch.service;

import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.common.util.SearchSanitizer;
import com.nexuswork.linksearch.dto.LinkSearchDtos.UnifiedSearchResultResponse;
import com.nexuswork.linksearch.mapper.LinkSearchQueryMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 내 작업 이슈와 지식 문서를 권한 필터링과 함께 통합 검색한다.
 */
@Service
@RequiredArgsConstructor
public class UnifiedSearchService {

    private final LinkSearchQueryMapper queryMapper;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 키워드 특수문자를 이스케이프하고 상속 ACL이 적용된 통합 검색 결과를 반환한다.
     */
    @Transactional(readOnly = true)
    public List<UnifiedSearchResultResponse> search(
            Long workspaceId,
            Long actorId,
            String keyword,
            Integer limit
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);

        if (keyword == null || keyword.trim().isEmpty()) {
            return List.of();
        }
        String escaped = SearchSanitizer.escapeLikeKeyword(keyword);
        int safeLimit = (limit == null || limit <= 0) ? 20 : Math.min(limit, 50);
        return queryMapper.searchUnified(workspaceId, actorId, escaped, safeLimit);
    }
}
