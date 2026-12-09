package com.gachi.watching.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.gachi.common.redis.RedisPublisher;
import com.gachi.user.dto.UserSummary;
import com.gachi.watching.dto.ContentChatSendRequest;
import com.gachi.watching.exception.WatchingSessionErrorCode;
import com.gachi.watching.exception.WatchingSessionException;
import com.gachi.watching.model.WatchingSession;
import com.gachi.watching.repository.WatchingSessionRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ContentChatServiceTest {

  @Mock
  private WatchingSessionRepository watchingSessionRepository;

  @Mock
  private RedisPublisher redisPublisher;

  @InjectMocks
  private ContentChatService contentChatService;

  @Test
  @DisplayName("현재 시청 세션과 sessionId가 일치하면 채팅을 발행한다.")
  void publishes_chat_when_session_id_matches() {
    UUID userId = UUID.randomUUID();
    UUID contentId = UUID.randomUUID();
    String sessionId = "current-session";
    WatchingSession watchingSession = WatchingSession.create(
        sessionId,
        new UserSummary(userId, "watcher", null),
        contentId);
    given(watchingSessionRepository.findByUserId(userId)).willReturn(
        Optional.of(watchingSession));

    contentChatService.sendChatMessage(
        new ContentChatSendRequest("hello"),
        contentId,
        userId,
        sessionId);

    verify(redisPublisher).publish(eq("/sub/contents/" + contentId + "/chat"), any());
  }

  @Test
  @DisplayName("현재 시청 세션과 sessionId가 다르면 예외를 던지고 채팅을 발행하지 않는다.")
  void rejects_chat_when_session_id_does_not_match() {
    UUID userId = UUID.randomUUID();
    UUID contentId = UUID.randomUUID();
    WatchingSession watchingSession = WatchingSession.create(
        "current-session",
        new UserSummary(userId, "watcher", null),
        contentId);
    given(watchingSessionRepository.findByUserId(userId)).willReturn(
        Optional.of(watchingSession));

    assertThatThrownBy(() -> contentChatService.sendChatMessage(
        new ContentChatSendRequest("hello"),
        contentId,
        userId,
        "replaced-session"))
        .isInstanceOfSatisfying(WatchingSessionException.class, exception ->
            assertThat(exception.getErrorCode()).isEqualTo(
                WatchingSessionErrorCode.WATCHING_SESSION__REPLACED));

    verify(redisPublisher, never()).publish(any(), any());
  }
}