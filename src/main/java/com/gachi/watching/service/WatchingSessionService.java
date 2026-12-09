package com.gachi.watching.service;

import com.gachi.common.pagination.CursorResponse;
import com.gachi.common.websocket.service.WebsocketControlService;
import com.gachi.content.dto.ContentSummary;
import com.gachi.content.service.ContentService;
import com.gachi.user.dto.UserDto;
import com.gachi.user.dto.UserSummary;
import com.gachi.user.service.UserService;
import com.gachi.watching.command.CreateWatchingSessionCommand;
import com.gachi.watching.dto.WatchingSessionDto;
import com.gachi.watching.dto.WatchingSessionQueryCondition;
import com.gachi.watching.enums.WatchingSessionSortBy;
import com.gachi.watching.event.WatchingSessionChangedEvent;
import com.gachi.watching.enums.ChangeType;
import com.gachi.watching.model.WatchingSession;
import com.gachi.watching.model.WatchingSessionResult;
import com.gachi.watching.repository.WatchingSessionRepository;
import com.gachi.watching.repository.WatchingSessionRepository.SliceResult;
import com.gachi.watching.util.mapper.WatchingSessionMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class WatchingSessionService {

  private final WatchingSessionRepository watchingSessionRepository;
  private final ApplicationEventPublisher applicationEventPublisher;
  private final WatchingSessionMapper watchingSessionMapper;
  private final ContentService contentService;
  private final UserService userService;
  private final WebsocketControlService websocketControlService;

  public WatchingSession create(CreateWatchingSessionCommand command) {
    contentService.validateExists(command.contentId());
    UserDto userDto = userService.getUser(command.userId());
    WatchingSession watchingSession = WatchingSession.create(
        command.sessionId(),
        UserSummary.from(userDto),
        command.contentId()
    );

    //나가지 않고 유지하고 있는 보는거(다른 탭에서 시청중)
    WatchingSession previous = watchingSessionRepository.findByUserId(command.userId()).orElse(null);

    WatchingSessionResult savedWatchingSession = watchingSessionRepository.save(watchingSession);
    applicationEventPublisher.publishEvent(
        new WatchingSessionChangedEvent(ChangeType.JOIN, savedWatchingSession.watchingSession(),
            savedWatchingSession.watcherCount()));
    //다른 세션(이전꺼)에  알림보내기
    if(previous!=null && !previous.getSessionId().equals(command.sessionId())){
      log.info("[시청 세션 교체] userId={}, prevSession={}, newSession={}",
          command.userId(), previous.getSessionId(), command.sessionId());
       websocketControlService.sendToSession(userDto.getEmail(),previous.getSessionId()
      ,"/queue/watching", Map.of("type", "REPLACED"));
    }
    return savedWatchingSession.watchingSession();
  }

  public void delete(String sessionId) {
    watchingSessionRepository.deleteBySessionId(sessionId)
        .ifPresent(deletedWatchingSession -> applicationEventPublisher.publishEvent(
            new WatchingSessionChangedEvent(ChangeType.LEAVE,
                deletedWatchingSession.watchingSession(), deletedWatchingSession.watcherCount())));
  }

  public WatchingSessionDto findByUserId(UUID userId) {
    WatchingSession watchingSession = watchingSessionRepository.findByUserId(userId).orElse(null);
    if (watchingSession == null) {
      return null;
    }
    ContentSummary content = ContentSummary.from(
        contentService.find(watchingSession.getContentId()));
    return watchingSessionMapper.toDto(watchingSession, content);
  }

  public CursorResponse<WatchingSessionDto> findAllByContentId(UUID contentId,
      WatchingSessionQueryCondition condition) {
    ContentSummary content = ContentSummary.from(contentService.find(contentId));

    SliceResult result = watchingSessionRepository.findAllByContentIdWithConditions(
        contentId, condition);
    List<WatchingSessionDto> data = result.data().stream()
        .map(s -> watchingSessionMapper.toDto(s, content)).toList();

    String nextCursor = null;
    UUID nextIdAfter = null;
    if (result.hasNext()) {
      WatchingSessionDto last = data.get(data.size() - 1);
      if (condition.sortBy() == WatchingSessionSortBy.createdAt) {
        nextCursor = last.createdAt().toString();
      }
      nextIdAfter = last.id();
    }
    return new CursorResponse<>(
        data,
        nextCursor,
        nextIdAfter,
        result.hasNext(),
        result.totalCount(),
        condition.sortBy().name(),
        condition.sortDirection()
    );
  }
}
