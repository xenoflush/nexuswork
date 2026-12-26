package com.nexuswork.tracker.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.ProjectEntity;
import com.nexuswork.tracker.domain.SprintEntity;
import com.nexuswork.tracker.domain.SprintState;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import com.nexuswork.tracker.dto.CreateSprintRequest;
import com.nexuswork.tracker.dto.SprintLifecycleRequest;
import com.nexuswork.tracker.dto.SprintResponse;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.ProjectRepository;
import com.nexuswork.tracker.repository.SprintRepository;
import com.nexuswork.tracker.repository.WorkflowStatusRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 스프린트 생성, 단일 활성 스프린트 제약 검증 및 종료 시 미완료 이슈 이관을 처리한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SprintService {

    private final SprintRepository sprintRepository;
    private final ProjectRepository projectRepository;
    private final IssueRepository issueRepository;
    private final WorkflowStatusRepository statusRepository;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 내 계획 상태(PLANNED)의 신규 스프린트를 생성한다.
     */
    @Transactional
    public SprintResponse createSprint(Long workspaceId, Long projectId, Long actorId, CreateSprintRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        SprintEntity sprint = SprintEntity.builder()
                .projectId(projectId)
                .name(request.name().trim())
                .goal(request.goal())
                .state(SprintState.PLANNED)
                .startDate(request.startDate())
                .endDate(request.endDate())
                .build();
        SprintEntity saved = sprintRepository.save(sprint);
        log.info("Sprint created: projectId={}, sprintId={}", projectId, saved.getId());
        return toResponse(saved);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트의 스프린트 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<SprintResponse> listSprints(Long workspaceId, Long projectId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireProjectInWorkspace(workspaceId, projectId);

        return sprintRepository.findByProjectIdOrderByIdDesc(projectId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 계획 상태의 스프린트를 시작하며 동일 프로젝트에 진행 중인 다른 스프린트가 있으면 차단한다.
     */
    @Transactional
    public SprintResponse startSprint(
            Long workspaceId,
            Long projectId,
            Long sprintId,
            Long actorId,
            SprintLifecycleRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        SprintEntity sprint = sprintRepository.findByIdAndProjectId(sprintId, projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "스프린트를 찾을 수 없습니다."));

        if (sprint.getState() != SprintState.PLANNED) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "계획(PLANNED) 상태의 스프린트만 시작할 수 있습니다.");
        }
        if (sprintRepository.existsByProjectIdAndState(projectId, SprintState.ACTIVE)) {
            throw new BusinessException(ErrorCode.ACTIVE_SPRINT_EXISTS);
        }

        LocalDate start = (request != null && request.startDate() != null) ? request.startDate() : LocalDate.now();
        LocalDate end = (request != null && request.endDate() != null) ? request.endDate() : start.plusWeeks(2);
        if (end.isBefore(start)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "스프린트 종료일은 시작일 이후여야 합니다.");
        }

        sprint.start(start, end);
        log.info("Sprint started: projectId={}, sprintId={}", projectId, sprintId);
        return toResponse(sprint);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 진행 중인 스프린트를 종료하고 DONE 상태가 아닌 미완료 이슈를 다음 스프린트 또는 백로그로 일괄 이관한다.
     */
    @Transactional
    public SprintResponse closeSprint(
            Long workspaceId,
            Long projectId,
            Long sprintId,
            Long actorId,
            SprintLifecycleRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        SprintEntity sprint = sprintRepository.findByIdAndProjectId(sprintId, projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "스프린트를 찾을 수 없습니다."));

        if (sprint.getState() != SprintState.ACTIVE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "진행 중(ACTIVE)인 스프린트만 종료할 수 있습니다.");
        }

        Long targetSprintId = request != null ? request.moveIncompleteToSprintId() : null;
        if (targetSprintId != null) {
            if (targetSprintId.equals(sprintId)) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "종료하는 동일한 스프린트로 이관할 수 없습니다.");
            }
            SprintEntity targetSprint = sprintRepository.findByIdAndProjectId(targetSprintId, projectId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이관 대상 스프린트를 찾을 수 없습니다."));
            if (targetSprint.getState() == SprintState.CLOSED) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "이미 종료된 스프린트로는 이관할 수 없습니다.");
            }
        }

        Set<Long> doneStatusIds = statusRepository.findByProjectIdOrderBySortOrderAscIdAsc(projectId)
                .stream()
                .filter(status -> status.getCategory() == StatusCategory.DONE)
                .map(WorkflowStatusEntity::getId)
                .collect(Collectors.toSet());

        List<IssueEntity> sprintIssues = issueRepository.findByProjectIdAndSprintId(projectId, sprintId);
        for (IssueEntity issue : sprintIssues) {
            if (!doneStatusIds.contains(issue.getStatusId())) {
                issue.reassignSprint(targetSprintId);
            }
        }

        sprint.close();
        log.info("Sprint closed: projectId={}, sprintId={}, targetSprintId={}", projectId, sprintId, targetSprintId);
        return toResponse(sprint);
    }

    private ProjectEntity requireProjectInWorkspace(Long workspaceId, Long projectId) {
        return projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
    }

    private SprintResponse toResponse(SprintEntity sprint) {
        return new SprintResponse(
                sprint.getId(),
                sprint.getProjectId(),
                sprint.getName(),
                sprint.getGoal(),
                sprint.getState(),
                sprint.getStartDate(),
                sprint.getEndDate()
        );
    }
}
