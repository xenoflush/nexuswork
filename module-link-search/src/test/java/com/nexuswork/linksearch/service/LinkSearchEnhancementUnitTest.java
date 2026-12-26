package com.nexuswork.linksearch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.common.storage.StoragePort;
import com.nexuswork.linksearch.domain.ActivityLogEntity;
import com.nexuswork.linksearch.domain.AttachmentEntity;
import com.nexuswork.linksearch.domain.EntityType;
import com.nexuswork.linksearch.mapper.LinkSearchQueryMapper;
import com.nexuswork.linksearch.repository.ActivityLogRepository;
import com.nexuswork.linksearch.repository.AttachmentRepository;
import com.nexuswork.linksearch.repository.EntityLinkRepository;
import com.nexuswork.tracker.domain.IssueEntity;
import com.nexuswork.tracker.domain.IssuePriority;
import com.nexuswork.tracker.domain.IssueType;
import com.nexuswork.tracker.domain.IssueWatcherEntity;
import com.nexuswork.tracker.mapper.IssueQueryMapper;
import com.nexuswork.tracker.repository.IssueRepository;
import com.nexuswork.tracker.repository.IssueWatcherRepository;
import com.nexuswork.tracker.service.IssueService;
import com.nexuswork.wiki.repository.PageRepository;
import com.nexuswork.wiki.service.PageService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈 첨부파일 5개 제한·고아 파일 롤백 정리·삭제 및 댓글 @멘션·워처 알림 팬아웃을 단위 테스트한다.
 */
@ExtendWith(MockitoExtension.class)
class LinkSearchEnhancementUnitTest {

    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private LinkSearchQueryMapper queryMapper;
    @Mock
    private IssueRepository issueRepository;
    @Mock
    private IssueWatcherRepository watcherRepository;
    @Mock
    private PageRepository pageRepository;
    @Mock
    private PageService pageService;
    @Mock
    private StoragePort storagePort;
    @Mock
    private AccessControlPort accessControlPort;
    @Mock
    private EntityLinkRepository linkRepository;
    @Mock
    private ActivityLogRepository activityLogRepository;
    @Mock
    private IssueQueryMapper issueQueryMapper;
    @Mock
    private IssueService issueService;
    @Mock
    private PresenceService presenceService;
    @Mock
    private NotificationService notificationService;

    private AttachmentService attachmentService;
    private EntityLinkService entityLinkService;

    @BeforeEach
    void setUp() {
        attachmentService = new AttachmentService(
                attachmentRepository, queryMapper, issueRepository, pageRepository,
                pageService, storagePort, accessControlPort
        );
        entityLinkService = new EntityLinkService(
                linkRepository, activityLogRepository, issueRepository, watcherRepository,
                pageRepository, issueQueryMapper, queryMapper, issueService, pageService,
                accessControlPort, presenceService, notificationService
        );
    }

    @Test
    void upload_rejectsWhenIssueAlreadyHas5AttachmentsBeforeStoringBytes() {
        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(issueRepository.findByIdAndWorkspaceIdForUpdate(500L, 1L)).thenReturn(Optional.of(issue));
        when(attachmentRepository.countByWorkspaceIdAndEntityTypeAndEntityId(1L, EntityType.ISSUE, 500L))
                .thenReturn(5L);

        MockMultipartFile sixthFile = new MockMultipartFile(
                "file", "sixth.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> attachmentService.upload(
                1L, EntityType.ISSUE, 500L, 10L, "Alice", sixthFile
        ))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT);

        verify(storagePort, never()).store(any(), any());
    }

    @Test
    void upload_cleansUpOrphanStorageFileOnTransactionRollback() {
        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(issueRepository.findByIdAndWorkspaceIdForUpdate(500L, 1L)).thenReturn(Optional.of(issue));
        when(attachmentRepository.countByWorkspaceIdAndEntityTypeAndEntityId(1L, EntityType.ISSUE, 500L))
                .thenReturn(0L);
        when(attachmentRepository.save(any(AttachmentEntity.class)))
                .thenThrow(new DataIntegrityViolationException("Simulated DB failure"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.txt", "text/plain", "body".getBytes(StandardCharsets.UTF_8)
        );

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThatThrownBy(() -> attachmentService.upload(1L, EntityType.ISSUE, 500L, 10L, "Alice", file))
                    .isInstanceOf(DataIntegrityViolationException.class);

            ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
            verify(storagePort).store(keyCaptor.capture(), any());
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            verify(storagePort).delete(keyCaptor.getValue());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void deleteAttachment_deletesEntityAndPhysicalFile() {
        IssueEntity issue = IssueEntity.builder()
                .workspaceId(1L).projectId(100L).issueKey("NEXUS-1").issueSeq(1L)
                .issueType(IssueType.TASK).priority(IssuePriority.MEDIUM).statusId(1L)
                .title("테스트").reporterId(10L).rankKey("n").build();
        ReflectionTestUtils.setField(issue, "id", 500L);

        AttachmentEntity attachment = AttachmentEntity.builder()
                .workspaceId(1L).entityType(EntityType.ISSUE).entityId(500L)
                .originalFilename("sample.txt").storageKey("1/abc.txt")
                .contentType("text/plain").fileSize(12L).uploadedBy(10L).build();
        ReflectionTestUtils.setField(attachment, "id", 88L);

        when(accessControlPort.requireWorkspaceRole(1L, 10L, WorkspaceRole.MEMBER)).thenReturn(WorkspaceRole.MEMBER);
        when(attachmentRepository.findByIdAndWorkspaceId(88L, 1L)).thenReturn(Optional.of(attachment));
        when(issueRepository.findById(500L)).thenReturn(Optional.of(issue));

        attachmentService.deleteAttachment(1L, 88L, 10L);

        verify(attachmentRepository).delete(attachment);
        verify(attachmentRepository).flush();
        verify(storagePort).delete("1/abc.txt");
    }

    @Test
    @SuppressWarnings("unchecked")
    void onIssueCommentCreated_notifiesOnlyValidMemberMentionsAndWatchersExcludingAuthor() {
        when(accessControlPort.isWorkspaceMember(1L, 20L)).thenReturn(true);
        when(accessControlPort.isWorkspaceMember(1L, 999L)).thenReturn(false);
        when(watcherRepository.findByIdIssueId(500L)).thenReturn(List.of(
                new IssueWatcherEntity(500L, 10L),
                new IssueWatcherEntity(500L, 30L)
        ));
        lenient().when(activityLogRepository.save(any(ActivityLogEntity.class))).thenAnswer(inv -> {
            ActivityLogEntity saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 77L);
            return saved;
        });

        IssueCommentCreatedEvent event = new IssueCommentCreatedEvent(
                1L, 100L, 500L, "NEXUS-1", "알림 테스트",
                700L, null, 10L, "Alice", "@Bob 확인 부탁드립니다.",
                false, Set.of(10L, 20L, 999L)
        );

        entityLinkService.onIssueCommentCreated(event);

        verify(notificationService).createCommentNotifications(
                eq(event), eq(Set.of(20L)), eq(Set.of(30L)), any()
        );
        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(presenceService).publishCommentNotification(eq(1L), payloadCaptor.capture());
        Map<String, Object> payload = payloadCaptor.getValue();
        assertThat((List<Long>) payload.get("mentionedUserIds")).containsExactly(20L);
        assertThat((List<Long>) payload.get("watcherUserIds")).containsExactly(30L);
        assertThat((List<Long>) payload.get("recipientUserIds")).containsExactlyInAnyOrder(20L, 30L);
    }
}
