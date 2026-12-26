package com.nexuswork.tracker.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.IssueActivityEvent;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.common.util.LexoRankCalculator;
import com.nexuswork.common.util.SearchSanitizer;
import com.nexuswork.tracker.domain.IssueCommentEntity;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.IssueWatcherEntity;
import com.nexuswork.tracker.domain.IssueWatcherId;
import com.nexuswork.tracker.domain.ProjectEntity;
import com.nexuswork.tracker.domain.ProjectSequenceEntity;
import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import com.nexuswork.tracker.dto.CreateIssueRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.CreateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentResponse;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentRow;
import com.nexuswork.tracker.dto.IssueCommentDtos.UpdateCommentRequest;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.dto.MoveIssueRequest;
import com.nexuswork.tracker.dto.UpdateIssueRequest;
import com.nexuswork.tracker.mapper.IssueQueryMapper;
import com.nexuswork.tracker.repository.IssueCommentRepository;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.IssueWatcherRepository;
import com.nexuswork.tracker.repository.ProjectRepository;
import com.nexuswork.tracker.repository.ProjectSequenceRepository;
import com.nexuswork.tracker.repository.SprintRepository;
import com.nexuswork.tracker.repository.WorkflowStatusRepository;
import com.nexuswork.tracker.repository.WorkflowTransitionRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 작업 이슈 생성(원자적 채번), 보고자·일정 관리, 워크플로우 전이, LexoRank 보드 이동·리밸런싱 및 1단계 대댓글 스레드를 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IssueService {

    private static final int DEFAULT_PAGE_LIMIT = 200;

    private final IssueRepository issueRepository;
    private final IssueCommentRepository commentRepository;
    private final IssueWatcherRepository watcherRepository;
    private final ProjectRepository projectRepository;
    private final ProjectSequenceRepository sequenceRepository;
    private final WorkflowStatusRepository statusRepository;
    private final WorkflowTransitionRepository transitionRepository;
    private final SprintRepository sprintRepository;
    private final IssueQueryMapper issueQueryMapper;
    private final AccessControlPort accessControlPort;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 시퀀스 비관적 잠금으로 중복 없는 이슈 키를 발급하고 보고자·담당자를 기본 워처로 등록해 이슈를 생성한다.
     */
    @Transactional
    public IssueSummaryResponse createIssue(
            Long workspaceId,
            Long projectId,
            AuthenticatedUser actor,
            CreateIssueRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        ProjectEntity project = requireProjectInWorkspace(workspaceId, projectId);

        Long resolvedStatusId = resolveTargetStatusId(projectId, request.statusId());
        validateSprintInProject(projectId, request.sprintId());
        validateParentIssueInProject(projectId, request.parentIssueId());
        validateAssigneeInWorkspace(workspaceId, request.assigneeId());

        ProjectSequenceEntity sequence = sequenceRepository.findByProjectIdForUpdate(projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INTERNAL_ERROR, "프로젝트 이슈 시퀀스를 찾을 수 없습니다."));
        long nextSeq = sequence.nextSequence();
        String issueKey = project.getProjectKey() + "-" + nextSeq;

        String maxRank = issueRepository.findMaxRankKeyByProjectId(projectId).orElse(null);
        String rankKey = (maxRank == null) ? LexoRankCalculator.initialRank() : LexoRankCalculator.between(maxRank, null);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(workspaceId)
                .projectId(projectId)
                .issueKey(issueKey)
                .issueSeq(nextSeq)
                .issueType(request.issueType() != null ? request.issueType() : IssueType.TASK)
                .priority(request.priority() != null ? request.priority() : IssuePriority.MEDIUM)
                .statusId(resolvedStatusId)
                .sprintId(request.sprintId())
                .parentIssueId(request.parentIssueId())
                .title(request.title().trim())
                .descriptionText(request.descriptionText())
                .reporterId(actor.userId())
                .assigneeId(request.assigneeId())
                .storyPoints(request.storyPoints())
                .rankKey(rankKey)
                .build();

        IssueEntity saved = issueRepository.saveAndFlush(issue);
        ensureWatcher(saved.getId(), actor.userId());
        ensureWatcher(saved.getId(), request.assigneeId());

        if (LexoRankCalculator.needsRebalance(rankKey)) {
            rebalanceProjectRanks(projectId);
        }

        eventPublisher.publishEvent(new IssueActivityEvent(
                workspaceId,
                projectId,
                saved.getId(),
                saved.getIssueKey(),
                saved.getTitle(),
                "ISSUE_CREATED",
                "이슈 생성",
                actor.userId(),
                actor.displayName()
        ));

        log.info("Issue created: workspaceId={}, projectId={}, issueKey={}", workspaceId, projectId, issueKey);
        return issueQueryMapper.selectIssueSummaryById(saved.getId());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 MyBatis 조인 쿼리로 필터링된 프로젝트 이슈 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<IssueSummaryResponse> listIssues(
            Long workspaceId,
            Long projectId,
            Long actorId,
            Long sprintId,
            boolean backlogOnly,
            Long statusId,
            Long assigneeId,
            String keyword,
            Integer limit,
            Integer offset
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireProjectInWorkspace(workspaceId, projectId);

        int safeLimit = (limit == null || limit <= 0) ? DEFAULT_PAGE_LIMIT : Math.min(limit, 500);
        int safeOffset = (offset == null || offset < 0) ? 0 : offset;
        String escaped = SearchSanitizer.escapeLikeKeyword(keyword);

        return issueQueryMapper.selectProjectIssues(
                projectId, sprintId, backlogOnly, statusId, assigneeId, escaped, safeLimit, safeOffset
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버 권한을 검증한 뒤 이슈 키로 단건 상세 정보를 조회한다.
     */
    @Transactional(readOnly = true)
    public IssueSummaryResponse getIssueByKey(Long workspaceId, String issueKey, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);

        IssueEntity issue = issueRepository.findByWorkspaceIdAndIssueKey(workspaceId, issueKey)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다: " + issueKey));
        return issueQueryMapper.selectIssueSummaryById(issue.getId());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 낙관적 잠금 및 일정을 검증해 이슈 상세를 수정하고 새 담당자를 워처에 자동 추가한다.
     */
    @Transactional
    public IssueSummaryResponse updateIssue(
            Long workspaceId,
            Long projectId,
            Long issueId,
            AuthenticatedUser actor,
            UpdateIssueRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        IssueEntity issue = issueRepository.findByIdAndProjectId(issueId, projectId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        if (request.expectedVersion() != null && !request.expectedVersion().equals(issue.getVersion())) {
            throw new BusinessException(
                    ErrorCode.VERSION_CONFLICT,
                    "다른 사용자가 먼저 이슈를 수정했습니다. 최신 내용을 확인해 주세요.",
                    Map.of("latestVersion", issue.getVersion())
            );
        }

        validateSprintInProject(projectId, request.sprintId());
        validateAssigneeInWorkspace(workspaceId, request.assigneeId());

        if (request.updateSchedule()
                && request.startDate() != null
                && request.dueDate() != null
                && request.dueDate().isBefore(request.startDate())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "마감일은 시작일 이후여야 합니다.");
        }

        issue.updateDetails(
                request.title(),
                request.descriptionText(),
                request.issueType(),
                request.priority(),
                request.assigneeId(),
                request.storyPoints(),
                request.sprintId()
        );
        if (request.updateSchedule()) {
            issue.updateSchedule(request.startDate(), request.dueDate());
        }
        issueRepository.flush();
        ensureWatcher(issue.getId(), request.assigneeId());

        eventPublisher.publishEvent(new IssueActivityEvent(
                workspaceId,
                projectId,
                issue.getId(),
                issue.getIssueKey(),
                issue.getTitle(),
                "ISSUE_UPDATED",
                "이슈 정보 수정",
                actor.userId(),
                actor.displayName()
        ));

        return issueQueryMapper.selectIssueSummaryById(issue.getId());
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버 여부를 검증하고 이슈의 보고자(Reporter)를 변경하며 워처로 자동 등록한다.
     */
    @Transactional
    public IssueSummaryResponse updateReporter(
            Long workspaceId,
            Long projectId,
            Long issueId,
            AuthenticatedUser actor,
            Long newReporterId
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        IssueEntity issue = issueRepository.findByIdAndProjectId(issueId, projectId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        if (!accessControlPort.isWorkspaceMember(workspaceId, newReporterId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "보고자는 해당 워크스페이스 소속 멤버여야 합니다.");
        }

        issue.changeReporter(newReporterId);
        issueRepository.flush();
        ensureWatcher(issue.getId(), newReporterId);

        eventPublisher.publishEvent(new IssueActivityEvent(
                workspaceId,
                projectId,
                issue.getId(),
                issue.getIssueKey(),
                issue.getTitle(),
                "REPORTER_UPDATED",
                "보고자 변경",
                actor.userId(),
                actor.displayName()
        ));

        return issueQueryMapper.selectIssueSummaryById(issue.getId());
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 보고자 본인 또는 워크스페이스 ADMIN 권한을 확인한 뒤 이슈를 소프트 삭제(보관)한다.
     */
    @Transactional
    public void archiveIssue(Long workspaceId, Long projectId, Long issueId, AuthenticatedUser actor) {
        WorkspaceRole role = accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        IssueEntity issue = issueRepository.findByIdAndProjectId(issueId, projectId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        if (!issue.getReporterId().equals(actor.userId()) && role != WorkspaceRole.ADMIN) {
            log.warn("Issue archive denied (not reporter or ADMIN): workspaceId={}, issueId={}, actorId={}",
                    workspaceId, issueId, actor.userId());
            throw new BusinessException(ErrorCode.FORBIDDEN, "보고자 본인 또는 ADMIN만 이슈를 보관할 수 있습니다.");
        }

        issue.archive();
        issueRepository.flush();

        eventPublisher.publishEvent(new IssueActivityEvent(
                workspaceId,
                projectId,
                issue.getId(),
                issue.getIssueKey(),
                issue.getTitle(),
                "ISSUE_ARCHIVED",
                "이슈 보관(삭제)",
                actor.userId(),
                actor.displayName()
        ));

        log.info("Issue archived: workspaceId={}, projectId={}, issueKey={}", workspaceId, projectId, issue.getIssueKey());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 칸반 보드 또는 백로그 드래그 이동 시 워크플로우 전이를 검증하고 O(1) LexoRank 행 갱신을 수행한다.
     */
    @Transactional
    public IssueSummaryResponse moveIssue(
            Long workspaceId,
            Long projectId,
            Long issueId,
            AuthenticatedUser actor,
            MoveIssueRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);

        IssueEntity issue = issueRepository.findByIdAndProjectId(issueId, projectId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        Long currentStatusId = issue.getStatusId();
        Long nextStatusId = request.targetStatusId() != null ? request.targetStatusId() : currentStatusId;
        if (!nextStatusId.equals(currentStatusId)) {
            statusRepository.findByIdAndProjectId(nextStatusId, projectId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "대상 상태를 찾을 수 없습니다."));
            boolean allowed = transitionRepository.existsByProjectIdAndFromStatusIdAndToStatusId(
                    projectId, currentStatusId, nextStatusId
            );
            if (!allowed) {
                throw new BusinessException(ErrorCode.INVALID_WORKFLOW_TRANSITION);
            }
        }

        Long nextSprintId = issue.getSprintId();
        if (request.updateSprint()) {
            validateSprintInProject(projectId, request.targetSprintId());
            nextSprintId = request.targetSprintId();
        }

        String newRankKey = computeMovedRank(projectId, issueId, request.prevIssueId(), request.nextIssueId(), issue.getRankKey());
        issue.move(nextStatusId, nextSprintId, newRankKey);
        issueRepository.flush();

        if (LexoRankCalculator.needsRebalance(newRankKey)) {
            rebalanceProjectRanks(projectId);
        }

        eventPublisher.publishEvent(new IssueActivityEvent(
                workspaceId,
                projectId,
                issue.getId(),
                issue.getIssueKey(),
                issue.getTitle(),
                "ISSUE_MOVED",
                "보드·상태 이동",
                actor.userId(),
                actor.displayName()
        ));

        log.info("Issue moved: issueKey={}, statusId={}, rankKey={}",
                issue.getIssueKey(), nextStatusId, newRankKey);
        return issueQueryMapper.selectIssueSummaryById(issue.getId());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 쿼리로 댓글과 1단계 대댓글을 조회한 뒤 O(N) 1-Pass로 스레드를 조립해 반환한다.
     */
    @Transactional(readOnly = true)
    public List<IssueCommentResponse> listComments(Long workspaceId, Long projectId, Long issueId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        requireProjectInWorkspace(workspaceId, projectId);
        issueRepository.findByIdAndProjectId(issueId, projectId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        List<IssueCommentRow> rows = issueQueryMapper.selectCommentsByIssueId(issueId);
        Map<Long, List<IssueCommentResponse>> repliesByParent = new LinkedHashMap<>();
        List<IssueCommentRow> roots = new ArrayList<>();

        for (IssueCommentRow row : rows) {
            if (row.parentCommentId() == null) {
                roots.add(row);
            } else if (!row.deleted()) {
                repliesByParent
                        .computeIfAbsent(row.parentCommentId(), ignored -> new ArrayList<>())
                        .add(toCommentResponse(row, List.of()));
            }
        }

        List<IssueCommentResponse> threaded = new ArrayList<>();
        for (IssueCommentRow root : roots) {
            List<IssueCommentResponse> replies = repliesByParent.getOrDefault(root.id(), List.of());
            if (root.deleted() && replies.isEmpty()) {
                continue;
            }
            threaded.add(toCommentResponse(root, List.copyOf(replies)));
        }
        return List.copyOf(threaded);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 원댓글 또는 1단계 답글을 등록하고 @멘션 검증 및 GitHub 공유 이벤트를 발행한다.
     */
    @Transactional
    public IssueCommentResponse addComment(
            Long workspaceId,
            Long projectId,
            Long issueId,
            AuthenticatedUser actor,
            CreateCommentRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        IssueEntity issue = issueRepository.findByIdAndProjectId(issueId, projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        Long parentCommentId = request.parentCommentId();
        if (parentCommentId != null) {
            IssueCommentEntity parent = commentRepository.findByIdAndIssueId(parentCommentId, issueId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "상위 댓글을 찾을 수 없습니다."));
            if (parent.isDeleted()) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "삭제된 댓글에는 답글을 작성할 수 없습니다.");
            }
            if (parent.getParentCommentId() != null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "대댓글에는 다시 답글을 작성할 수 없습니다.");
            }
        }

        Set<Long> validMentionIds = filterWorkspaceMentions(workspaceId, request.mentionedUserIds());
        String trimmedBody = request.body().trim();

        IssueCommentEntity comment = IssueCommentEntity.builder()
                .issueId(issue.getId())
                .parentCommentId(parentCommentId)
                .authorId(actor.userId())
                .body(trimmedBody)
                .build();
        IssueCommentEntity saved = commentRepository.saveAndFlush(comment);

        eventPublisher.publishEvent(new IssueCommentCreatedEvent(
                workspaceId,
                projectId,
                issue.getId(),
                issue.getIssueKey(),
                issue.getTitle(),
                saved.getId(),
                parentCommentId,
                actor.userId(),
                actor.displayName(),
                trimmedBody,
                request.shareToGithub(),
                validMentionIds
        ));

        eventPublisher.publishEvent(new IssueActivityEvent(
                workspaceId,
                projectId,
                issue.getId(),
                issue.getIssueKey(),
                issue.getTitle(),
                parentCommentId != null ? "REPLY_ADDED" : "COMMENT_ADDED",
                parentCommentId != null ? "이슈 대댓글 등록" : "이슈 댓글 등록",
                actor.userId(),
                actor.displayName()
        ));

        IssueCommentRow row = issueQueryMapper.selectCommentById(saved.getId());
        return toCommentResponse(row, List.of());
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 작성자 본인 확인 후 삭제되지 않은 댓글의 본문을 수정한다.
     */
    @Transactional
    public IssueCommentResponse updateComment(
            Long workspaceId,
            Long projectId,
            Long issueId,
            Long commentId,
            AuthenticatedUser actor,
            UpdateCommentRequest request
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        issueRepository.findByIdAndProjectId(issueId, projectId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        IssueCommentEntity comment = commentRepository.findByIdAndIssueId(commentId, issueId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "댓글을 찾을 수 없습니다."));
        if (comment.isDeleted()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "삭제된 댓글은 수정할 수 없습니다.");
        }
        if (!comment.getAuthorId().equals(actor.userId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "본인이 작성한 댓글만 수정할 수 있습니다.");
        }

        comment.editBody(request.body().trim());
        commentRepository.flush();
        IssueCommentRow row = issueQueryMapper.selectCommentById(commentId);
        return toCommentResponse(row, List.of());
    }

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 작성자 본인 또는 ADMIN 권한 확인 후 댓글을 소프트 삭제 처리한다.
     */
    @Transactional
    public void deleteComment(
            Long workspaceId,
            Long projectId,
            Long issueId,
            Long commentId,
            AuthenticatedUser actor
    ) {
        WorkspaceRole role = accessControlPort.requireWorkspaceRole(workspaceId, actor.userId(), WorkspaceRole.MEMBER);
        requireProjectInWorkspace(workspaceId, projectId);
        issueRepository.findByIdAndProjectId(issueId, projectId)
                .filter(i -> !i.isArchived())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이슈를 찾을 수 없습니다."));

        IssueCommentEntity comment = commentRepository.findByIdAndIssueId(commentId, issueId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "댓글을 찾을 수 없습니다."));

        if (!comment.getAuthorId().equals(actor.userId()) && role != WorkspaceRole.ADMIN) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "댓글을 삭제할 권한이 없습니다.");
        }
        if (!comment.isDeleted()) {
            comment.softDelete();
        }
    }

    private Set<Long> filterWorkspaceMentions(Long workspaceId, List<Long> rawMentionIds) {
        if (rawMentionIds == null || rawMentionIds.isEmpty()) {
            return Set.of();
        }
        Set<Long> valid = new LinkedHashSet<>();
        for (Long userId : rawMentionIds) {
            if (userId != null && accessControlPort.isWorkspaceMember(workspaceId, userId)) {
                valid.add(userId);
            }
        }
        return Set.copyOf(valid);
    }

    private IssueCommentResponse toCommentResponse(IssueCommentRow row, List<IssueCommentResponse> replies) {
        String displayBody = row.deleted() ? "삭제된 댓글입니다." : row.body();
        return new IssueCommentResponse(
                row.id(),
                row.issueId(),
                row.parentCommentId(),
                row.authorId(),
                row.authorName(),
                row.authorAvatarColor(),
                displayBody,
                row.edited(),
                row.deleted(),
                row.externalSource(),
                row.externalAuthorName(),
                row.createdAt(),
                row.updatedAt(),
                replies
        );
    }

    private void ensureWatcher(Long issueId, Long userId) {
        if (userId != null) {
            IssueWatcherId watcherId = new IssueWatcherId(issueId, userId);
            if (!watcherRepository.existsById(watcherId)) {
                watcherRepository.save(new IssueWatcherEntity(issueId, userId));
            }
        }
    }

    private String computeMovedRank(
            Long projectId,
            Long movingIssueId,
            Long prevIssueId,
            Long nextIssueId,
            String currentRank
    ) {
        if (prevIssueId == null && nextIssueId == null) {
            return currentRank;
        }
        String prevRank = null;
        if (prevIssueId != null && !prevIssueId.equals(movingIssueId)) {
            prevRank = issueRepository.findByIdAndProjectId(prevIssueId, projectId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "이전 기준 이슈를 찾을 수 없습니다."))
                    .getRankKey();
        }
        String nextRank = null;
        if (nextIssueId != null && !nextIssueId.equals(movingIssueId)) {
            nextRank = issueRepository.findByIdAndProjectId(nextIssueId, projectId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "다음 기준 이슈를 찾을 수 없습니다."))
                    .getRankKey();
        }
        if (prevRank == null && nextRank == null) {
            return currentRank;
        }
        return LexoRankCalculator.between(prevRank, nextRank);
    }

    private void rebalanceProjectRanks(Long projectId) {
        List<IssueEntity> ordered = issueRepository.findByProjectIdOrderByRankKeyAscIdAsc(projectId);
        List<String> balanced = LexoRankCalculator.generateBalancedRanks(ordered.size());
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).assignRankKey(balanced.get(i));
        }
        log.info("Rebalanced issue ranks: projectId={}, count={}", projectId, ordered.size());
    }

    private ProjectEntity requireProjectInWorkspace(Long workspaceId, Long projectId) {
        return projectRepository.findByIdAndWorkspaceId(projectId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
    }

    private Long resolveTargetStatusId(Long projectId, Long requestedStatusId) {
        if (requestedStatusId != null) {
            return statusRepository.findByIdAndProjectId(requestedStatusId, projectId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "워크플로우 상태를 찾을 수 없습니다."))
                    .getId();
        }
        List<WorkflowStatusEntity> statuses = statusRepository.findByProjectIdOrderBySortOrderAscIdAsc(projectId);
        if (statuses.isEmpty()) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "프로젝트에 설정된 워크플로우 상태가 없습니다.");
        }
        return statuses.get(0).getId();
    }

    private void validateSprintInProject(Long projectId, Long sprintId) {
        if (sprintId != null && sprintRepository.findByIdAndProjectId(sprintId, projectId).isEmpty()) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "해당 프로젝트에 속한 스프린트가 아닙니다.");
        }
    }

    private void validateParentIssueInProject(Long projectId, Long parentIssueId) {
        if (parentIssueId != null && issueRepository.findByIdAndProjectId(parentIssueId, projectId).isEmpty()) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "상위 이슈를 찾을 수 없습니다.");
        }
    }

    private void validateAssigneeInWorkspace(Long workspaceId, Long assigneeId) {
        if (assigneeId != null && !accessControlPort.isWorkspaceMember(workspaceId, assigneeId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "담당자는 해당 워크스페이스 소속 멤버여야 합니다.");
        }
    }
}
