package com.gachi.watching.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.gachi.common.websocket.service.WebsocketControlService;
import com.gachi.content.service.ContentService;
import com.gachi.user.dto.UserDto;
import com.gachi.user.dto.UserSummary;
import com.gachi.user.enums.Role;
import com.gachi.user.service.UserService;
import com.gachi.watching.command.CreateWatchingSessionCommand;
import com.gachi.watching.model.WatchingSession;
import com.gachi.watching.model.WatchingSessionResult;
import com.gachi.watching.repository.WatchingSessionRepository;
import com.gachi.watching.util.mapper.WatchingSessionMapper;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class WatchingSessionServiceTest {

  private static final String EMAIL = "watcher@example.com";
  private static final String SESSION_ID = "current-session";

  @Mock
  private WatchingSessionRepository watchingSessionRepository;

  @Mock
  private ApplicationEventPublisher applicationEventPublisher;

  @Mock
  private WatchingSessionMapper watchingSessionMapper;

  @Mock
  private ContentService contentService;

  @Mock
  private UserService userService;

  @Mock
  private WebsocketControlService websocketControlService;

  @InjectMocks
  private WatchingSessionService watchingSessionService;

  @Test
  @DisplayName("이전 시청 세션의 sessionId가 다르면 이전 연결에 교체 알림을 보낸다.")
  void notifies_previous_session_when_session_id_differs() {
    UUID userId = UUID.randomUUID();
    UUID contentId = UUID.randomUUID();
    UserDto user = user(userId);
    WatchingSession previousSession = WatchingSession.create(
        "previous-session",
        UserSummary.from(user),
        contentId);
    given(userService.getUser(userId)).willReturn(user);
    given(watchingSessionRepository.findByUserId(userId)).willReturn(
        Optional.of(previousSession));
    given(watchingSessionRepository.save(any(WatchingSession.class))).willReturn(
        new WatchingSessionResult(previousSession, 1));

    watchingSessionService.create(new CreateWatchingSessionCommand(SESSION_ID, userId, contentId));

    verify(websocketControlService).sendToSession(
        EMAIL,
        "previous-session",
        "/queue/watching",
        Map.of("type", "REPLACED"));
  }

  @Test
  @DisplayName("이전 시청 세션이 없으면 교체 알림을 보내지 않는다.")
  void does_not_notify_when_previous_session_is_absent() {
    UUID userId = UUID.randomUUID();
    UUID contentId = UUID.randomUUID();
    UserDto user = user(userId);
    given(userService.getUser(userId)).willReturn(user);
    given(watchingSessionRepository.findByUserId(userId)).willReturn(Optional.empty());
    given(watchingSessionRepository.save(any(WatchingSession.class))).willReturn(
        new WatchingSessionResult(
            WatchingSession.create(SESSION_ID, UserSummary.from(user), contentId), 1));

    watchingSessionService.create(new CreateWatchingSessionCommand(SESSION_ID, userId, contentId));

    verifyNoInteractions(websocketControlService);
  }

  @Test
  @DisplayName("이전 시청 세션과 sessionId가 같으면 교체 알림을 보내지 않는다.")
  void does_not_notify_when_previous_session_id_matches() {
    UUID userId = UUID.randomUUID();
    UUID contentId = UUID.randomUUID();
    UserDto user = user(userId);
    WatchingSession sameSession = WatchingSession.create(
        SESSION_ID,
        UserSummary.from(user),
        contentId);
    given(userService.getUser(userId)).willReturn(user);
    given(watchingSessionRepository.findByUserId(userId)).willReturn(
        Optional.of(sameSession));
    given(watchingSessionRepository.save(any(WatchingSession.class))).willReturn(
        new WatchingSessionResult(sameSession, 1));

    watchingSessionService.create(new CreateWatchingSessionCommand(SESSION_ID, userId, contentId));

    verifyNoInteractions(websocketControlService);
  }

  private UserDto user(UUID userId) {
    return new UserDto(userId, Instant.now(), EMAIL, "watcher", null, Role.USER, false);
  }
}