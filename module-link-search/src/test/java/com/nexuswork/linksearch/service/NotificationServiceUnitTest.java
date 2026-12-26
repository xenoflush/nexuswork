package com.nexuswork.linksearch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexuswork.common.event.IssueCommentCreatedEvent;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.linksearch.domain.NotificationEntity;
import com.nexuswork.linksearch.dto.LinkSearchDtos.NotificationResponse;
import com.nexuswork.linksearch.dto.LinkSearchDtos.NotificationSummaryResponse;
import com.nexuswork.linksearch.repository.NotificationRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: @멘션 및 워처 알림 생성 시 중복 병합, 작성자 제외 및 읽음 처리 동작을 단위 테스트한다.
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceUnitTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private AccessControlPort accessControlPort;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(notificationRepository, accessControlPort);
    }

    @Test
    @SuppressWarnings("unchecked")
    void createCommentNotifications_prioritizesMentionWithoutDuplicates() {
        IssueCommentCreatedEvent event = new IssueCommentCreatedEvent(
                1L, 100L, 500L, "NEXUS-1", "테스트 이슈",
                700L, null, 10L, "Alice", "@Bob 확인 바랍니다.",
                false, Set.of(20L)
        );

        notificationService.createCommentNotifications(event, Set.of(20L), Set.of(10L, 20L, 30L), "확인 바랍니다.");

        ArgumentCaptor<List<NotificationEntity>> listCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationRepository).saveAll(listCaptor.capture());
        List<NotificationEntity> saved = listCaptor.getValue();

        assertThat(saved).hasSize(2);
        assertThat(saved).anySatisfy(n -> {
            assertThat(n.getRecipientUserId()).isEqualTo(20L);
            assertThat(n.getNotificationType()).isEqualTo("COMMENT_MENTION");
        });
        assertThat(saved).anySatisfy(n -> {
            assertThat(n.getRecipientUserId()).isEqualTo(30L);
            assertThat(n.getNotificationType()).isEqualTo("WATCHER_COMMENT");
        });
    }

    @Test
    void listAndMarkRead_updatesUnreadState() {
        NotificationEntity entity = NotificationEntity.builder()
                .workspaceId(1L).recipientUserId(20L).actorId(10L).actorName("Alice")
                .issueId(500L).issueKey("NEXUS-1").issueTitle("테스트").commentId(700L)
                .notificationType("COMMENT_MENTION").message("Alice님이 멘션했습니다.").build();
        ReflectionTestUtils.setField(entity, "id", 88L);

        when(accessControlPort.requireWorkspaceRole(1L, 20L, WorkspaceRole.VIEWER)).thenReturn(WorkspaceRole.MEMBER);
        when(notificationRepository.countByWorkspaceIdAndRecipientUserIdAndReadFalse(1L, 20L)).thenReturn(1L);
        when(notificationRepository.findTop40ByWorkspaceIdAndRecipientUserIdOrderByIdDesc(1L, 20L))
                .thenReturn(List.of(entity));
        when(notificationRepository.findByIdAndWorkspaceIdAndRecipientUserId(88L, 1L, 20L))
                .thenReturn(Optional.of(entity));

        NotificationSummaryResponse listRes = notificationService.listMyNotifications(1L, 20L);
        assertThat(listRes.unreadCount()).isEqualTo(1L);
        assertThat(listRes.notifications()).hasSize(1);

        NotificationResponse readRes = notificationService.markAsRead(1L, 88L, 20L);
        assertThat(readRes.read()).isTrue();
        assertThat(entity.getReadAt()).isNotNull();

        notificationService.markAllAsRead(1L, 20L);
        verify(notificationRepository).markAllRead(any(), any(), any());
    }
}
