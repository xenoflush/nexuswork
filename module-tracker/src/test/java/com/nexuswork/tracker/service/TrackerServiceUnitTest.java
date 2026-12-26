package com.nexuswork.tracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.tracker.domain.IssueCommentEntity;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.IssueWatcherEntity;
import com.nexuswork.tracker.domain.IssueWatcherId;
import com.nexuswork.tracker.domain.ProjectEntity;
import com.nexuswork.tracker.domain.SprintEntity;
import com.nexuswork.tracker.domain.SprintState;
import com.nexuswork.tracker.domain.StatusCategory;
import com.nexuswork.tracker.domain.WorkflowStatusEntity;
import com.nexuswork.tracker.dto.IssueCommentDtos.CreateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentResponse;
import com.nexuswork.tracker.dto.IssueCommentDtos.IssueCommentRow;
import com.nexuswork.tracker.dto.IssueCommentDtos.UpdateCommentRequest;
import com.nexuswork.tracker.dto.IssueCommentDtos.WatcherSummaryResponse;
import com.nexuswork.tracker.dto.IssueSummaryResponse;
import com.nexuswork.tracker.dto.MoveIssueRequest;
import com.nexuswork.tracker.dto.SprintLifecycleRequest;
import com.nexuswork.tracker.mapper.IssueQueryMapper;
import com.nexuswork.tracker.repository.IssueCommentRepository;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.IssueWatcherRepository;
import com.nexuswork.tracker.repository.ProjectRepository;
import com.nexuswork.tracker.repository.ProjectSequenceRepository;
import com.nexuswork.tracker.repository.SprintRepository;
import com.nexuswork.tracker.repository.WorkflowStatusRepository;
import com.nexuswork.tracker.repository.WorkflowTransitionRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 스프린트 단일 활성 제약, 미완료 이슈 이관 규칙 및 워크플로우 전이 차단 로직을 단위 테스트한다.
 */
@ExtendWith(MockitoExtension.class)
class TrackerServiceUnitTest {

    @Mock
    private SprintRepository sprintRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private IssueRepository issueRepository;
    @Mock
    private WorkflowStatusRepository statusRepository;
    @Mock
    private WorkflowTransitionRepository transitionRepository;
    @Mock
    private ProjectSequenceRepository sequenceRepository;
    @Mock
    private IssueCommentRepository commentRepository;
    @Mock
    private IssueWatcherRepository watcherRepository;
    @Mock
    private IssueQueryMapper issueQueryMapper;
    @Mock
    private AccessControlPort accessControlPort;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SprintService sprintService;
    private IssueService issueService;
    private IssueWatcherService issueWatcherService;

    @BeforeEach
    void setUp() {
        sprintService = new SprintService(
                sprintRepository, projectRepository, issueRepository, statusRepository, accessControlPort
        );
        issueService = new IssueService(
                issueRepository, commentRepository, watcherRepository, projectRepository, sequenceRepository,
                statusRepository, transitionRepository, sprintRepository, issueQueryMapper,
                accessControlPort, eventPublisher
        );
        issueWatcherService = new IssueWatcherService(
                watcherRepository, issueRepository, projectRepository, issueQueryMapper, accessControlPort
        );
    }

    @Test
    void startSprint_rejectsWhenAnotherActiveSprintExists() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        SprintEntity planned = SprintEntity.builder()
                .projectId(100L).name("Sprint 2").state(SprintState.PLANNED).build();
        ReflectionTestUtils.setField(planned, "id", 20L);

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(sprintRepository.findByIdAndProjectId(20L, 100L)).thenReturn(Optional.of(planned));
        when(sprintRepository.existsByProjectIdAndState(100L, SprintState.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> sprintService.startSprint(1L, 100L, 20L, 10L, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACTIVE_SPRINT_EXISTS);
    }

    @Test
    void closeSprint_movesOnlyIncompleteIssuesToTargetSprint() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        SprintEntity activeSprint = SprintEntity.builder()
                .projectId(100L).name("Sprint 1").state(SprintState.ACTIVE).build();
        ReflectionTestUtils.setField(activeSprint, "id", 10L);

        SprintEntity nextSprint = SprintEntity.builder()
                .projectId(100L).name("Sprint 2").state(SprintState.PLANNED).build();
        ReflectionTestUtils.setField(nextSprint, "id", 20L);

        WorkflowStatusEntity todoStatus = WorkflowStatusEntity.builder()
                .projectId(100L).name("할 일").category(StatusCategory.TODO).sortOrder(1).color("#64748B").build();
        ReflectionTestUtils.setField(todoStatus, "id", 1L);

        WorkflowStatusEntity doneStatus = WorkflowStatusEntity.builder()
                .projectId(100L).name("완료").category(StatusCategory.DONE).sortOrder(2).color("#059669").build();
        ReflectionTestUtils.setField(doneStatus, "id", 2L);

        IssueEntity openIssue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .sprintId(10L).title("미완료").reporterId(10L).rankKey("n").build();
        IssueEntity doneIssue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-2").issueSeq(2L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(2L)
                .sprintId(10L).title("완료됨").reporterId(10L).rankKey("t").build();

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(sprintRepository.findByIdAndProjectId(10L, 100L)).thenReturn(Optional.of(activeSprint));
        when(sprintRepository.findByIdAndProjectId(20L, 100L)).thenReturn(Optional.of(nextSprint));
        when(statusRepository.findByProjectIdOrderBySortOrderAscIdAsc(100L)).thenReturn(List.of(todoStatus, doneStatus));
        when(issueRepository.findByProjectIdAndSprintId(100L, 10L)).thenReturn(List.of(openIssue, doneIssue));

        var result = sprintService.closeSprint(
                1L, 100L, 10L, 10L, new SprintLifecycleRequest(null, null, 20L)
        );

        assertThat(result.state()).isEqualTo(SprintState.CLOSED);
        assertThat(openIssue.getSprintId()).isEqualTo(20L);
        assertThat(doneIssue.getSprintId()).isEqualTo(10L);
    }

    @Test
    void moveIssue_blocksDisallowedWorkflowTransition() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        WorkflowStatusEntity targetStatus = WorkflowStatusEntity.builder()
                .projectId(100L).name("완료").category(StatusCategory.DONE).sortOrder(4).color("#059669").build();
        ReflectionTestUtils.setField(targetStatus, "id", 4L);

        AuthenticatedUser actor = new AuthenticatedUser(10L, "alice@nexuswork.local", "Alice");
        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(statusRepository.findByIdAndProjectId(4L, 100L)).thenReturn(Optional.of(targetStatus));
        when(transitionRepository.existsByProjectIdAndFromStatusIdAndToStatusId(100L, 1L, 4L)).thenReturn(false);

        assertThatThrownBy(() -> issueService.moveIssue(
                1L, 100L, 500L, actor, new MoveIssueRequest(4L, null, false, null, null)
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_WORKFLOW_TRANSITION);
    }

    @Test
    void addComment_rejectsSecondLevelReply() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        IssueCommentEntity replyComment = IssueCommentEntity.builder()
                .issueId(500L).parentCommentId(700L).authorId(10L).body("1단계 대댓글").build();
        ReflectionTestUtils.setField(replyComment, "id", 701L);

        AuthenticatedUser actor = new AuthenticatedUser(10L, "alice@nexuswork.local", "Alice");
        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(commentRepository.findByIdAndIssueId(701L, 500L)).thenReturn(Optional.of(replyComment));

        assertThatThrownBy(() -> issueService.addComment(
                1L, 100L, 500L, actor, new CreateCommentRequest("2단계 답글 불가", 701L, false, List.of())
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void addComment_rejectsReplyToDeletedRootComment() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        IssueCommentEntity deletedRoot = IssueCommentEntity.builder()
                .issueId(500L).authorId(10L).body("원본 댓글").build();
        ReflectionTestUtils.setField(deletedRoot, "id", 700L);
        deletedRoot.softDelete();

        AuthenticatedUser actor = new AuthenticatedUser(10L, "alice@nexuswork.local", "Alice");
        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(commentRepository.findByIdAndIssueId(700L, 500L)).thenReturn(Optional.of(deletedRoot));

        assertThatThrownBy(() -> issueService.addComment(
                1L, 100L, 500L, actor, new CreateCommentRequest("삭제 댓글 답글", 700L, false, List.of())
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void addComment_createsFirstLevelReplyAndPublishesMentionAndShareEvent() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        IssueCommentEntity rootComment = IssueCommentEntity.builder()
                .issueId(500L).authorId(10L).body("루트 댓글").build();
        ReflectionTestUtils.setField(rootComment, "id", 700L);

        AuthenticatedUser actor = new AuthenticatedUser(10L, "alice@nexuswork.local", "Alice");
        Instant now = Instant.now();
        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        lenient().when(accessControlPort.isWorkspaceMember(1L, 20L)).thenReturn(true);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(commentRepository.findByIdAndIssueId(700L, 500L)).thenReturn(Optional.of(rootComment));
        when(commentRepository.save(any(IssueCommentEntity.class))).thenAnswer(invocation -> {
            IssueCommentEntity entity = invocation.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 702L);
            return entity;
        });
        lenient().when(issueQueryMapper.selectCommentById(702L)).thenReturn(new IssueCommentRow(
                702L, 500L, 700L, 10L, "Alice", "#2563EB",
                "1단계 답글입니다.", false, false, null, null, now, now
        ));

        IssueCommentResponse response = issueService.addComment(
                1L, 100L, 500L, actor, new CreateCommentRequest("1단계 답글입니다.", 700L, true, List.of(20L))
        );

        assertThat(response.id()).isEqualTo(702L);
        assertThat(response.parentCommentId()).isEqualTo(700L);
        assertThat(response.body()).isEqualTo("1단계 답글입니다.");

        ArgumentCaptor<IssueCommentCreatedEvent> eventCaptor = ArgumentCaptor.forClass(IssueCommentCreatedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        IssueCommentCreatedEvent published = eventCaptor.getValue();
        assertThat(published.commentId()).isEqualTo(702L);
        assertThat(published.parentCommentId()).isEqualTo(700L);
        assertThat(published.shareToGithub()).isTrue();
        assertThat(published.mentionedUserIds()).contains(20L);
    }

    @Test
    void listComments_preservesDeletedRootWithActiveReplyAndFiltersDeletedLeaves() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        Instant now = Instant.now();
        List<IssueCommentRow> rows = List.of(
                new IssueCommentRow(1L, 500L, null, 10L, "Alice", "#2563EB", "활성 루트", false, false, null, null, now, now),
                new IssueCommentRow(2L, 500L, 1L, 20L, "Bob", "#059669", "활성 답글", false, false, null, null, now, now),
                new IssueCommentRow(3L, 500L, 1L, 20L, "Bob", "#059669", "삭제된 댓글입니다.", false, true, null, null, now, now),
                new IssueCommentRow(4L, 500L, null, 10L, "Alice", "#2563EB", "삭제된 댓글입니다.", false, true, null, null, now, now),
                new IssueCommentRow(5L, 500L, 4L, 20L, "Bob", "#059669", "남아있는 답글", false, false, null, null, now, now),
                new IssueCommentRow(6L, 500L, null, 10L, "Alice", "#2563EB", "삭제된 댓글입니다.", false, true, null, null, now, now),
                new IssueCommentRow(7L, 500L, null, 10L, "Alice", "#2563EB", "삭제된 댓글입니다.", false, true, null, null, now, now),
                new IssueCommentRow(8L, 500L, 7L, 20L, "Bob", "#059669", "삭제된 댓글입니다.", false, true, null, null, now, now)
        );

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.VIEWER)).thenReturn(WorkspaceRole.VIEWER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(issueQueryMapper.selectCommentsByIssueId(500L)).thenReturn(rows);

        List<IssueCommentResponse> result = issueService.listComments(1L, 100L, 500L, 10L);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).id()).isEqualTo(1L);
        assertThat(result.get(0).replies()).extracting(IssueCommentResponse::id).containsExactly(2L);
        assertThat(result.get(1).id()).isEqualTo(4L);
        assertThat(result.get(1).deleted()).isTrue();
        assertThat(result.get(1).body()).isEqualTo("삭제된 댓글입니다.");
        assertThat(result.get(1).replies()).extracting(IssueCommentResponse::id).containsExactly(5L);
    }

    @Test
    void updateComment_allowsOnlyAuthor() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        IssueCommentEntity comment = IssueCommentEntity.builder()
                .issueId(500L).authorId(10L).body("원본 댓글").build();
        ReflectionTestUtils.setField(comment, "id", 700L);

        AuthenticatedUser otherUser = new AuthenticatedUser(20L, "bob@nexuswork.local", "Bob");
        AuthenticatedUser author = new AuthenticatedUser(10L, "alice@nexuswork.local", "Alice");
        Instant now = Instant.now();

        when(accessControlPort.requireWorkspaceRole(1L, 20L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.ADMIN);
        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(commentRepository.findByIdAndIssueId(700L, 500L)).thenReturn(Optional.of(comment));
        lenient().when(commentRepository.save(any(IssueCommentEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(issueQueryMapper.selectCommentById(700L)).thenReturn(new IssueCommentRow(
                700L, 500L, null, 10L, "Alice", "#2563EB",
                "수정된 본문", true, false, null, null, now, now
        ));

        assertThatThrownBy(() -> issueService.updateComment(
                1L, 100L, 500L, 700L, otherUser, new UpdateCommentRequest("타인 수정")
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        IssueCommentResponse updated = issueService.updateComment(
                1L, 100L, 500L, 700L, author, new UpdateCommentRequest("수정된 본문")
        );

        assertThat(comment.isEdited()).isTrue();
        assertThat(comment.getBody()).isEqualTo("수정된 본문");
        assertThat(updated.edited()).isTrue();
        assertThat(updated.body()).isEqualTo("수정된 본문");
    }

    @Test
    void deleteComment_allowsAdminOrAuthorAndMasksBody() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        IssueCommentEntity comment = IssueCommentEntity.builder()
                .issueId(500L).authorId(10L).body("민감한 내용").build();
        ReflectionTestUtils.setField(comment, "id", 700L);

        AuthenticatedUser otherMember = new AuthenticatedUser(20L, "bob@nexuswork.local", "Bob");
        AuthenticatedUser admin = new AuthenticatedUser(30L, "admin@nexuswork.local", "Admin");

        when(accessControlPort.requireWorkspaceRole(1L, 20L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(accessControlPort.requireWorkspaceRole(1L, 30L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.ADMIN);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(commentRepository.findByIdAndIssueId(700L, 500L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> issueService.deleteComment(1L, 100L, 500L, 700L, otherMember))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        issueService.deleteComment(1L, 100L, 500L, 700L, admin);

        assertThat(comment.isDeleted()).isTrue();
        assertThat(comment.getBody()).isEqualTo("삭제된 댓글입니다.");
        assertThat(comment.getDeletedAt()).isNotNull();
    }

    @Test
    void updateReporter_validatesMembershipAndRegistersWatcher() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        AuthenticatedUser actor = new AuthenticatedUser(10L, "alice@nexuswork.local", "Alice");
        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(accessControlPort.isWorkspaceMember(1L, 999L)).thenReturn(false);
        when(accessControlPort.isWorkspaceMember(1L, 20L)).thenReturn(true);
        lenient().when(watcherRepository.existsById(new IssueWatcherId(500L, 20L))).thenReturn(false);
        lenient().when(issueQueryMapper.selectIssueSummaryById(500L)).thenReturn(new IssueSummaryResponse(
                500L, 1L, 100L, "NEXUS-1", IssueType.TASK, IssuePriority.MEDIUM,
                1L, "할 일", StatusCategory.TODO, "#64748B", null, null, null,
                "테스트", null, 20L, "Bob", null, null, null, null, "n", 0L, 0L, Instant.now()
        ));

        assertThatThrownBy(() -> issueService.updateReporter(1L, 100L, 500L, actor, 999L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        IssueSummaryResponse updated = issueService.updateReporter(1L, 100L, 500L, actor, 20L);

        assertThat(issue.getReporterId()).isEqualTo(20L);
        assertThat(updated.reporterId()).isEqualTo(20L);
        verify(watcherRepository).save(any(IssueWatcherEntity.class));
    }

    @Test
    void watcherService_togglesWatchStateAndBlocksNonMemberAdd() {
        ProjectEntity project = ProjectEntity.builder()
                .workspaceId(1L).projectKey("NEXUS").name("Nexus").leadUserId(10L).build();
        ReflectionTestUtils.setField(project, "id", 100L);

        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.VIEWER)).thenReturn(WorkspaceRole.MEMBER);
        lenient().when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER))
                .thenReturn(WorkspaceRole.MEMBER);
        when(projectRepository.findByIdAndWorkspaceId(100L, 1L)).thenReturn(Optional.of(project));
        when(issueRepository.findByIdAndProjectId(500L, 100L)).thenReturn(Optional.of(issue));
        when(watcherRepository.existsById(new IssueWatcherId(500L, 10L))).thenReturn(true);
        when(issueQueryMapper.selectWatchersByIssueId(500L)).thenReturn(List.of());
        when(accessControlPort.isWorkspaceMember(1L, 999L)).thenReturn(false);

        WatcherSummaryResponse toggled = issueWatcherService.toggleWatch(1L, 100L, 500L, 10L);

        verify(watcherRepository).deleteById(new IssueWatcherId(500L, 10L));
        assertThat(toggled.watching()).isFalse();

        assertThatThrownBy(() -> issueWatcherService.addWatcher(1L, 100L, 500L, 999L, 10L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }
}
