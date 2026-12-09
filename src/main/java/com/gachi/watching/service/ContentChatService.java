package com.gachi.watching.service;

import com.gachi.common.redis.RedisPublisher;
import com.gachi.user.dto.UserSummary;
import com.gachi.watching.dto.ContentChatDto;
import com.gachi.watching.dto.ContentChatSendRequest;
import com.gachi.watching.exception.WatchingSessionErrorCode;
import com.gachi.watching.exception.WatchingSessionException;
import com.gachi.watching.model.WatchingSession;
import com.gachi.watching.repository.WatchingSessionRepository;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ContentChatService {

  private final WatchingSessionRepository watchingSessionRepository;
  private final RedisPublisher redisPublisher;

  public void sendChatMessage(ContentChatSendRequest request,
      UUID contentId, UUID userId, String sessionId) {
    WatchingSession watchingSession = watchingSessionRepository.findByUserId(userId)
        .orElseThrow(
            () -> {
              log.error("해당 사용자의 시청 세션을 찾을 수 없음. userId={}", userId);
              return new WatchingSessionException(
                  WatchingSessionErrorCode.WATCHING_SESSION__NOT_FOUND,
                  Map.of("userId", userId));
            });
    if (!contentId.equals(watchingSession.getContentId())) {
      log.error("구독한 시청세션과 채팅방의 콘텐츠 아이디 불일치 userId={}, watching-contentId={}, chat-contentId={}",
          userId, watchingSession.getContentId(), contentId);
      throw new WatchingSessionException(
          WatchingSessionErrorCode.WATCHING_SESSION__CONTENT_MISMATCH,
          Map.of(
              "userId", userId,
              "watching-session-contentId", watchingSession.getContentId(),
              "content-chat-contentId", contentId));
    }
    if (!sessionId.equals(watchingSession.getSessionId())) {
      log.warn("현재 시청 연결이 아닌 웹소켓 세션의 채팅 차단 userId={}, wsSessionId={}, currentWsSessionId={}",
          userId, sessionId, watchingSession.getSessionId());
      throw new WatchingSessionException(
          WatchingSessionErrorCode.WATCHING_SESSION__REPLACED,
          Map.of("userId", userId, "sessionId", sessionId));
    }
    String destination = String.format("/sub/contents/%s/chat", contentId);
    UserSummary sender = watchingSession.getWatcher();
    // TODO: [김민형] 욕설 필터링 추가
    ContentChatDto message = new ContentChatDto(sender, request.content());
    redisPublisher.publish(destination, message);
  }
}
