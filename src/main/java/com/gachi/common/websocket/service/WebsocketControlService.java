package com.gachi.common.websocket.service;

import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebsocketControlService {

  private final SimpMessagingTemplate messagingTemplate;
  private final MessageChannel clientOutboundChannel;
  private final SimpUserRegistry userRegistry;
  private static final String FORCE_DISCONNECT_MESSAGE = "FORCE_CLOSE_BY_SERVER";

  public void sendToSession(String username, String sessionId, String destination, Object payload) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
    accessor.setSessionId(sessionId);
    accessor.setLeaveMutable(true);
    log.debug("[멀티 시청 금지]: username={}, sessionId={}, destination={}", username, sessionId, destination);
    messagingTemplate.convertAndSendToUser(username, destination, payload,
        accessor.getMessageHeaders());

  }
  public void sendForceLogoutSignal(String email) {

    SimpUser simpUser = userRegistry.getUser(email);

    if (simpUser == null) {
      return;
    }
    String message = "Disconnect By Logout";
    simpUser.getSessions().forEach(session -> sendErrorFrame(session.getId(), message));
  }

  private void sendErrorFrame(String sessionId, String payloadMessage) {
    try {
      StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.ERROR);

      accessor.setSessionId(sessionId);
      accessor.setMessage(FORCE_DISCONNECT_MESSAGE); // 에러 사유 메시지

      byte[] payload = payloadMessage == null ? new byte[0] : payloadMessage.getBytes(
          StandardCharsets.UTF_8);

      Message<byte[]> message = MessageBuilder.createMessage(
          payload,
          accessor.getMessageHeaders()
      );

      clientOutboundChannel.send(message);
    } catch (Exception e) {
      log.warn("Failed to send disconnect message. sessionId={}", sessionId, e);
    }
  }
}
