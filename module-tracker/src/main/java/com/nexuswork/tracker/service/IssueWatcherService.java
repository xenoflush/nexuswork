package com.nexuswork.tracker.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.tracker.domain.IssueWatcherEntity;
import com.nexuswork.tracker.domain.IssueWatcherId;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueWatcherResponse;
import com.nexuswork.tracker.dto.IssueCommentDtos.WatcherSummaryResponse;
import com.nexuswork.tracker.mapper.IssueQueryMapper;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.IssueWatcherRepository;
import com.nexuswork.tracker.repository.ProjectRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈 지켜보는 사람(Watcher) 목록 조회, 본인 토글 및 멤버 추가·제거를 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IssueWatcherService {

    private final IssueWatcherRepository watcherRepository;
    private final IssueRepository issueRepository;
    private final ProjectRepository projectRepository;
    private final IssueQueryMapper issueQueryMapper;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 이슈를 지켜보는 사용자 목록과 현재 사용자의 구독 여부를 반환한다.
     */
    @Transactional(readOnly = true)
    public WatcherSummaryResponse listWatchers(Long workspaceId, Long projectId, Long issueId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireIssueInProject(workspaceId, projectId, issueId);

        List<IssueWatcherResponse> watchers = issueQueryMapper.selectWatchersByIssueId(issueId);
        boolean watching = watchers.stream().anyMatch(w -> w.userId().equals(actorId));
        return new WatcherSummaryResponse(watching, watchers);
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 현재 로그인 사용자의 이슈 지켜보기 상태를 토글한다.
     */
    @Transactional
    public WatcherSummaryResponse toggleWatch(Long workspaceId, Long projectId, Long issueId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireIssueInProject(workspaceId, projectId, issueId);

        IssueWatcherId id = new IssueWatcherId(issueId, actorId);
        if (watcherRepository.existsById(id)) {
            watcherRepository.deleteById(id);
        } else {
            watcherRepository.save(new IssueWatcherEntity(issueId, actorId));
        }
        watcherRepository.flush();
        return listWatchers(workspaceId, projectId, issueId, actorId);
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버를 특정 이슈의 지켜보는 사람으로 추가한다.
     */
    @Transactional
    public WatcherSummaryResponse addWatcher(
            Long workspaceId,
            Long projectId,
            Long issueId,
            Long targetUserId,
            Long actorId
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireIssueInProject(workspaceId, projectId, issueId);

        if (!accessControlPort.isWorkspaceMember(workspaceId, targetUserId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "워크스페이스 멤버만 지켜보는 사람으로 추가할 수 있습니다.");
        }
        IssueWatcherId id = new IssueWatcherId(issueId, targetUserId);
        if (!watcherRepository.existsById(id)) {
            watcherRepository.saveAndFlush(new IssueWatcherEntity(issueId, targetUserId));
        }
        log.info("Watcher added: issueId={}, targetUserId={}", issueId, targetUserId);
        return listWatchers(workspaceId, projectId, issueId, actorId);
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 이슈에서 특정 지켜보는 사람을 제거한다.
     */
    @Transactional
    public WatcherSummaryResponse removeWatcher(
            Long workspaceId,
            Long projectId,
            Long issueId,
            Long targetUserId,
            Long actorId
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireIssueInProject(workspaceId, projectId, issueId);

        watcherRepository.deleteById(new IssueWatcherId(issueId, targetUserId));
        watcherRepository.flush();
        return listWatchers(workspaceId, projectId, issueId, actorId);
    }

    private void requireIssueInProject(Long workspaceId, Long projectId, Long issueId) {
        projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
        issueRepository.findByIdAndProjectId(issueId, projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));
    }
}
