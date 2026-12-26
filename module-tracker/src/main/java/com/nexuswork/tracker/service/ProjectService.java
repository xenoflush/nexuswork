package com.nexuswork.tracker.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.tracker.domain.ProjectEntity;
import com.nexuswork.tracker.domain.ProjectSequenceEntity;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import com.nexuswork.tracker.domain.WorkflowTransitionEntity;
import com.nexuswork.tracker.dto.CreateProjectRequest;
import com.nexuswork.tracker.dto.CreateWorkflowStatusRequest;
import com.nexuswork.tracker.dto.ProjectResponse;
import com.nexuswork.tracker.dto.ProjectResponse.WorkflowStatusResponse;
import com.nexuswork.tracker.repository.ProjectRepository;
import com.nexuswork.tracker.repository.ProjectSequenceRepository;
import com.nexuswork.tracker.repository.WorkflowStatusRepository;
import com.nexuswork.tracker.repository.WorkflowTransitionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 트래커 프로젝트 생성, 기본 워크플로우 상태·전이 시드 및 커스텀 컬럼 관리를 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectSequenceRepository sequenceRepository;
    private final WorkflowStatusRepository statusRepository;
    private final WorkflowTransitionRepository transitionRepository;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트를 생성하고 이슈 채번 시퀀스 및 기본 워크플로우(4개 컬럼과 전이 규칙)를 초기화한다.
     */
    @Transactional
    public ProjectResponse createProject(Long workspaceId, Long actorId, CreateProjectRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);

        String normalizedKey = request.projectKey().trim().toUpperCase(Locale.ROOT);
        if (projectRepository.existsByWorkspaceIdAndProjectKey(workspaceId, normalizedKey)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 존재하는 프로젝트 키입니다: " + normalizedKey);
        }

        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(workspaceId)
                .projectKey(normalizedKey)
                .name(request.name().trim())
                .description(request.description())
                .leadUserId(actorId)
                .build();
        ProjectEntity saved = projectRepository.save(project);
        sequenceRepository.save(new ProjectSequenceEntity(saved.getId()));

        List<WorkflowStatusEntity> statuses = seedDefaultWorkflow(saved.getId());
        log.info("Project created: workspaceId={}, projectId={}, projectKey={}",
                workspaceId, saved.getId(), saved.getProjectKey());

        return toProjectResponse(saved, statuses);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: N+1 없이 워크스페이스 내 모든 프로젝트와 상태 컬럼을 일괄 조회한다.
     */
    @Transactional(readOnly = true)
    public List<ProjectResponse> listProjects(Long workspaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);

        List<ProjectEntity> projects = projectRepository.findByWorkspaceIdOrderByIdAsc(workspaceId);
        if (projects.isEmpty()) {
            return List.of();
        }

        List<Long> projectIds = projects.stream().map(ProjectEntity::getId).toList();
        Map<Long, List<WorkflowStatusEntity>> statusByProject = statusRepository
                .findByProjectIdInOrderBySortOrderAscIdAsc(projectIds)
                .stream()
                .collect(Collectors.groupingBy(WorkflowStatusEntity::getProjectId));

        return projects.stream()
                .map(p -> toProjectResponse(p, statusByProject.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 프로젝트의 상세 및 워크플로우 상태 목록을 반환한다.
     */
    @Transactional(readOnly = true)
    public ProjectResponse getProject(Long workspaceId, Long projectId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);

        ProjectEntity project = projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
        List<WorkflowStatusEntity> statuses = statusRepository.findByProjectIdOrderBySortOrderAscIdAsc(projectId);
        return toProjectResponse(project, statuses);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트에 커스텀 상태 컬럼을 추가하고 기존 상태들과의 양방향 전이 규칙을 연결한다.
     */
    @Transactional
    public WorkflowStatusResponse addWorkflowStatus(
            Long workspaceId,
            Long projectId,
            Long actorId,
            CreateWorkflowStatusRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        ProjectEntity project = projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));

        List<WorkflowStatusEntity> existing = statusRepository.findByProjectIdOrderBySortOrderAscIdAsc(project.getId());
        int nextOrder = existing.isEmpty() ? 1 : existing.get(existing.size() - 1).getSortOrder() + 1;
        String color = (request.color() != null && !request.color().isBlank()) ? request.color().trim() : "#64748B";

        WorkflowStatusEntity newStatus = statusRepository.save(WorkflowStatusEntity.builder()
                .projectId(project.getId())
                .name(request.name().trim())
                .category(request.category())
                .sortOrder(nextOrder)
                .color(color)
                .build());

        List<WorkflowTransitionEntity> newTransitions = new ArrayList<>();
        for (WorkflowStatusEntity other : existing) {
            newTransitions.add(WorkflowTransitionEntity.builder()
                    .projectId(project.getId())
                    .fromStatusId(other.getId())
                    .toStatusId(newStatus.getId())
                    .build());
            newTransitions.add(WorkflowTransitionEntity.builder()
                    .projectId(project.getId())
                    .fromStatusId(newStatus.getId())
                    .toStatusId(other.getId())
                    .build());
        }
        if (!newTransitions.isEmpty()) {
            transitionRepository.saveAll(newTransitions);
        }

        log.info("Workflow status added: projectId={}, statusId={}, name={}",
                project.getId(), newStatus.getId(), newStatus.getName());
        return toStatusResponse(newStatus);
    }

    private List<WorkflowStatusEntity> seedDefaultWorkflow(Long projectId) {
        List<WorkflowStatusEntity> savedStatuses = statusRepository.saveAll(List.of(
                WorkflowStatusEntity.builder()
                        .projectId(projectId).name("할 일").category(StatusCategory.TODO)
                        .sortOrder(1).color("#64748B").build(),
                WorkflowStatusEntity.builder()
                        .projectId(projectId).name("진행 중").category(StatusCategory.IN_PROGRESS)
                        .sortOrder(2).color("#2563EB").build(),
                WorkflowStatusEntity.builder()
                        .projectId(projectId).name("리뷰 중").category(StatusCategory.IN_PROGRESS)
                        .sortOrder(3).color("#7C3AED").build(),
                WorkflowStatusEntity.builder()
                        .projectId(projectId).name("완료").category(StatusCategory.DONE)
                        .sortOrder(4).color("#059669").build()
        ));

        List<WorkflowTransitionEntity> transitions = new ArrayList<>();
        for (WorkflowStatusEntity from : savedStatuses) {
            for (WorkflowStatusEntity to : savedStatuses) {
                if (!from.getId().equals(to.getId())) {
                    transitions.add(WorkflowTransitionEntity.builder()
                            .projectId(projectId)
                            .fromStatusId(from.getId())
                            .toStatusId(to.getId())
                            .build());
                }
            }
        }
        transitionRepository.saveAll(transitions);
        return savedStatuses;
    }

    private ProjectResponse toProjectResponse(ProjectEntity project, List<WorkflowStatusEntity> statuses) {
        List<WorkflowStatusResponse> statusDtos = statuses.stream()
                .map(this::toStatusResponse)
                .toList();
        return new ProjectResponse(
                project.getId(),
                project.getWorkspaceId(),
                project.getProjectKey(),
                project.getName(),
                project.getDescription(),
                project.getLeadUserId(),
                statusDtos,
                project.getCreatedAt()
        );
    }

    private WorkflowStatusResponse toStatusResponse(WorkflowStatusEntity status) {
        return new WorkflowStatusResponse(
                status.getId(),
                status.getName(),
                status.getCategory(),
                status.getSortOrder(),
                status.getColor()
        );
    }
}
