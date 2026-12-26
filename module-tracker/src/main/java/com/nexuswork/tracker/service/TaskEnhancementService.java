package com.nexuswork.tracker.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.tracker.domain.IssueChecklistEntity;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.IssueLabelEntity;
import com.nexuswork.tracker.domain.IssueLabelId;
import com.nexuswork.tracker.domain.IssueRelationEntity;
import com.nexuswork.tracker.domain.IssueRelationType;
import com.nexuswork.tracker.domain.LabelEntity;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.ChecklistItemResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateChecklistItemRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateIssueRelationRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.CreateLabelRequest;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueLabelMappingRow;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueRelationResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueTaskOverviewResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueTaskOverviewRow;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.IssueTaskPanelResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.LabelResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.MyTaskItemResponse;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.MyTaskItemRow;
import com.nexuswork.tracker.dto.TaskEnhancementDtos.SubtaskItemResponse;
import com.nexuswork.tracker.mapper.TaskEnhancementQueryMapper;
import com.nexuswork.tracker.repository.IssueChecklistRepository;
import com.nexuswork.tracker.repository.IssueLabelRepository;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.IssueRelationRepository;
import com.nexuswork.tracker.repository.LabelRepository;
import com.nexuswork.tracker.repository.ProjectRepository;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 라벨, 인라인 체크리스트, 서브태스크 순환 방지, 블로킹 의존성(BFS 사이클 검증) 및 내 작업 뷰를 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskEnhancementService {

    private static final int MAX_PARENT_DEPTH = 10;

    private final ProjectRepository projectRepository;
    private final IssueRepository issueRepository;
    private final LabelRepository labelRepository;
    private final IssueLabelRepository issueLabelRepository;
    private final IssueChecklistRepository checklistRepository;
    private final IssueRelationRepository relationRepository;
    private final TaskEnhancementQueryMapper queryMapper;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: N+1 없이 프로젝트 전체 이슈의 일정·진행률·라벨·블로킹 요약 정보를 일괄 조회한다.
     */
    @Transactional(readOnly = true)
    public List<IssueTaskOverviewResponse> getProjectTaskOverviews(Long workspaceId, Long projectId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireProjectInWorkspace(workspaceId, projectId);

        List<IssueTaskOverviewRow> rows = queryMapper.selectProjectTaskOverviews(projectId);
        if (rows.isEmpty()) {
            return List.of();
        }

        List<Long> issueIds = rows.stream().map(IssueTaskOverviewRow::issueId).toList();
        Map<Long, List<LabelResponse>> labelsByIssue = batchLoadLabels(issueIds);

        return rows.stream()
                .map(r -> new IssueTaskOverviewResponse(
                        r.issueId(),
                        r.startDate(),
                        r.dueDate(),
                        r.subtaskTotal(),
                        r.subtaskDone(),
                        r.checklistTotal(),
                        r.checklistDone(),
                        r.openBlockerCount(),
                        labelsByIssue.getOrDefault(r.issueId(), List.of())
                ))
                .toList();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 이슈 상세 패널에 표시할 라벨, 체크리스트, 하위 태스크, 블로킹 의존성을 조회한다.
     */
    @Transactional(readOnly = true)
    public IssueTaskPanelResponse getIssueTaskPanel(Long workspaceId, Long projectId, Long issueId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireProjectInWorkspace(workspaceId, projectId);
        IssueEntity issue = requireIssueInProject(projectId, issueId);

        Map<Long, List<LabelResponse>> labelMap = batchLoadLabels(List.of(issueId));
        List<ChecklistItemResponse> checklists = checklistRepository.findByIssueIdOrderBySortOrderAscIdAsc(issueId)
                .stream()
                .map(this::toChecklistResponse)
                .toList();
        List<SubtaskItemResponse> subtasks = queryMapper.selectSubtasks(issueId);
        List<IssueRelationResponse> relations = queryMapper.selectRelationsForIssue(issueId);

        return new IssueTaskPanelResponse(
                issue.getId(),
                issue.getParentIssueId(),
                issue.getStartDate(),
                issue.getDueDate(),
                labelMap.getOrDefault(issueId, List.of()),
                checklists,
                subtasks,
                relations
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 사용자에게 할당된 미완료 작업을 마감일·지연 여부와 함께 조회한다.
     */
    @Transactional(readOnly = true)
    public List<MyTaskItemResponse> getMyTasks(Long workspaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);

        List<MyTaskItemRow> rows = queryMapper.selectMyOpenTasks(workspaceId, actorId);
        if (rows.isEmpty()) {
            return List.of();
        }

        List<Long> issueIds = rows.stream().map(MyTaskItemRow::id).toList();
        Map<Long, List<LabelResponse>> labelsByIssue = batchLoadLabels(issueIds);
        LocalDate today = LocalDate.now();

        return rows.stream()
                .map(r -> new MyTaskItemResponse(
                        r.id(),
                        r.projectId(),
                        r.projectKey(),
                        r.issueKey(),
                        r.issueType(),
                        r.priority(),
                        r.statusId(),
                        r.statusName(),
                        r.statusCategory(),
                        r.statusColor(),
                        r.title(),
                        r.startDate(),
                        r.dueDate(),
                        r.dueDate() != null && r.dueDate().isBefore(today),
                        r.checklistTotal(),
                        r.checklistDone(),
                        r.openBlockerCount(),
                        labelsByIssue.getOrDefault(r.id(), List.of())
                ))
                .toList();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 내 라벨 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<LabelResponse> listProjectLabels(Long workspaceId, Long projectId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireProjectInWorkspace(workspaceId, projectId);

        return labelRepository.findByProjectIdOrderByNameAsc(projectId)
                .stream()
                .map(l -> new LabelResponse(l.getId(), l.getName(), l.getColor()))
                .toList();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 내 신규 라벨을 생성한다.
     */
    @Transactional
    public LabelResponse createLabel(Long workspaceId, Long projectId, Long actorId, CreateLabelRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        String trimmedName = request.name().trim();
        if (labelRepository.existsByProjectIdAndNameIgnoreCase(projectId, trimmedName)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 존재하는 라벨 이름입니다: " + trimmedName);
        }

        String color = (request.color() != null && !request.color().isBlank()) ? request.color().trim() : "#0EA5E9";
        LabelEntity saved = labelRepository.save(LabelEntity.builder()
                .workspaceId(workspaceId)
                .projectId(projectId)
                .name(trimmedName)
                .color(color)
                .build());

        log.info("Label created: projectId={}, labelId={}, name={}", projectId, saved.getId(), saved.getName());
        return new LabelResponse(saved.getId(), saved.getName(), saved.getColor());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈에 프로젝트 라벨을 연결한다.
     */
    @Transactional
    public void attachLabel(Long workspaceId, Long projectId, Long issueId, Long labelId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        requireIssueInProject(projectId, issueId);
        labelRepository.findByIdAndProjectId(labelId, projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "라벨을 찾을 수 없습니다."));

        IssueLabelId id = new IssueLabelId(issueId, labelId);
        if (!issueLabelRepository.existsById(id)) {
            issueLabelRepository.save(new IssueLabelEntity(issueId, labelId));
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈에서 라벨 연결을 해제한다.
     */
    @Transactional
    public void detachLabel(Long workspaceId, Long projectId, Long issueId, Long labelId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        requireIssueInProject(projectId, issueId);
        issueLabelRepository.deleteById(new IssueLabelId(issueId, labelId));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈에 체크리스트 항목을 추가한다.
     */
    @Transactional
    public ChecklistItemResponse addChecklistItem(
            Long workspaceId,
            Long projectId,
            Long issueId,
            Long actorId,
            CreateChecklistItemRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        requireIssueInProject(projectId, issueId);

        List<IssueChecklistEntity> existing = checklistRepository.findByIssueIdOrderBySortOrderAscIdAsc(issueId);
        int nextOrder = existing.isEmpty() ? 1 : existing.get(existing.size() - 1).getSortOrder() + 1;

        IssueChecklistEntity saved = checklistRepository.save(IssueChecklistEntity.builder()
                .issueId(issueId)
                .title(request.title().trim())
                .completed(false)
                .sortOrder(nextOrder)
                .createdBy(actorId)
                .build());

        return toChecklistResponse(saved);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 체크리스트 항목의 완료 상태를 토글한다.
     */
    @Transactional
    public ChecklistItemResponse toggleChecklistItem(
            Long workspaceId,
            Long projectId,
            Long issueId,
            Long itemId,
            Long actorId
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        requireIssueInProject(projectId, issueId);

        IssueChecklistEntity item = checklistRepository.findByIdAndIssueId(itemId, issueId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "체크리스트 항목을 찾을 수 없습니다."));
        item.toggleCompleted();
        return toChecklistResponse(item);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 체크리스트 항목을 삭제한다.
     */
    @Transactional
    public void deleteChecklistItem(Long workspaceId, Long projectId, Long issueId, Long itemId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        requireIssueInProject(projectId, issueId);

        IssueChecklistEntity item = checklistRepository.findByIdAndIssueId(itemId, issueId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "체크리스트 항목을 찾을 수 없습니다."));
        checklistRepository.delete(item);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈의 상위 부모 이슈를 설정하며 자기 자신 및 순환 참조 계층을 차단한다.
     */
    @Transactional
    public void setIssueParent(Long workspaceId, Long projectId, Long issueId, Long parentIssueId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        IssueEntity issue = requireIssueInProject(projectId, issueId);

        if (parentIssueId == null) {
            issue.changeParentIssueId(null);
            return;
        }
        if (parentIssueId.equals(issueId)) {
            throw new BusinessException(ErrorCode.ISSUE_CYCLE_DETECTED, "자기 자신을 상위 이슈로 지정할 수 없습니다.");
        }

        Set<Long> visited = new HashSet<>();
        Long cursor = parentIssueId;
        int depth = 0;

        while (cursor != null) {
            if (cursor.equals(issueId) || !visited.add(cursor) || depth >= MAX_PARENT_DEPTH) {
                throw new BusinessException(ErrorCode.ISSUE_CYCLE_DETECTED, "순환 또는 최대 깊이를 초과하는 상위 이슈 연결입니다.");
            }
            IssueEntity parent = requireIssueInProject(projectId, cursor);
            cursor = parent.getParentIssueId();
            depth++;
        }

        issue.changeParentIssueId(parentIssueId);
        log.info("Issue parent updated: issueId={}, parentIssueId={}", issueId, parentIssueId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 간 의존·블로킹 관계를 등록하며 BLOCKS 유형의 경우 BFS로 순환 블로킹을 O(V+E)로 사전 차단한다.
     */
    @Transactional
    public List<IssueRelationResponse> addIssueRelation(
            Long workspaceId,
            Long projectId,
            Long sourceIssueId,
            Long actorId,
            CreateIssueRelationRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        requireIssueInProject(projectId, sourceIssueId);
        requireIssueInProject(projectId, request.targetIssueId());

        if (sourceIssueId.equals(request.targetIssueId())) {
            throw new BusinessException(ErrorCode.ISSUE_CYCLE_DETECTED, "동일한 이슈 간 의존성을 설정할 수 없습니다.");
        }

        boolean exists = relationRepository.existsBySourceIssueIdAndTargetIssueIdAndRelationType(
                sourceIssueId, request.targetIssueId(), request.relationType()
        );
        if (exists) {
            return queryMapper.selectRelationsForIssue(sourceIssueId);
        }

        if (request.relationType() == IssueRelationType.BLOCKS) {
            ensureNoBlockingCycle(projectId, sourceIssueId, request.targetIssueId());
        }

        relationRepository.saveAndFlush(IssueRelationEntity.builder()
                .workspaceId(workspaceId)
                .projectId(projectId)
                .sourceIssueId(sourceIssueId)
                .targetIssueId(request.targetIssueId())
                .relationType(request.relationType())
                .createdBy(actorId)
                .build());

        log.info("Issue relation added: projectId={}, source={}, target={}, type={}",
                projectId, sourceIssueId, request.targetIssueId(), request.relationType());
        return queryMapper.selectRelationsForIssue(sourceIssueId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 간 의존 관계를 삭제한다.
     */
    @Transactional
    public void removeIssueRelation(Long workspaceId, Long projectId, Long relationId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        IssueRelationEntity relation = relationRepository.findByIdAndProjectId(relationId, projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈 관계 정보를 찾을 수 없습니다."));
        relationRepository.delete(relation);
    }

    private void ensureNoBlockingCycle(Long projectId, Long sourceId, Long targetId) {
        List<IssueRelationEntity> edges = relationRepository
                .findByProjectIdAndRelationType(projectId, IssueRelationType.BLOCKS);
        Map<Long, List<Long>> adjacency = new HashMap<>();
        for (IssueRelationEntity edge : edges) {
            adjacency.computeIfAbsent(edge.getSourceIssueId(), ignored -> new ArrayList<>())
                    .add(edge.getTargetIssueId());
        }

        // Check if sourceId is already reachable from targetId; adding sourceId -> targetId would form a cycle.
        Queue<Long> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        queue.add(targetId);
        visited.add(targetId);

        while (!queue.isEmpty()) {
            Long current = queue.poll();
            if (current.equals(sourceId)) {
                throw new BusinessException(
                        ErrorCode.ISSUE_CYCLE_DETECTED,
                        "순환 블로킹 의존성이 감지되어 연결할 수 없습니다."
                );
            }
            for (Long next : adjacency.getOrDefault(current, List.of())) {
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
    }

    private Map<Long, List<LabelResponse>> batchLoadLabels(List<Long> issueIds) {
        if (issueIds.isEmpty()) {
            return Map.of();
        }
        List<IssueLabelMappingRow> mappings = queryMapper.selectLabelsByIssueIds(issueIds);
        Map<Long, List<LabelResponse>> grouped = new HashMap<>();
        for (IssueLabelMappingRow row : mappings) {
            grouped.computeIfAbsent(row.issueId(), ignored -> new ArrayList<>())
                    .add(new LabelResponse(row.labelId(), row.name(), row.color()));
        }
        return grouped;
    }

    private ChecklistItemResponse toChecklistResponse(IssueChecklistEntity entity) {
        return new ChecklistItemResponse(
                entity.getId(),
                entity.getIssueId(),
                entity.getTitle(),
                entity.isCompleted(),
                entity.getSortOrder()
        );
    }

    private void requireProjectInWorkspace(Long workspaceId, Long projectId) {
        projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
    }

    private IssueEntity requireIssueInProject(Long projectId, Long issueId) {
        return issueRepository.findByIdAndProjectId(issueId, projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));
    }
}
