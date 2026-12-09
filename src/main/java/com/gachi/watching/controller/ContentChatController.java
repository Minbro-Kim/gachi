package com.gachi.watching.controller;

import com.gachi.auth.userdetails.ModuPlyUserDetails;
import com.gachi.watching.dto.ContentChatSendRequest;
import com.gachi.watching.service.ContentChatService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ContentChatController {

  private final ContentChatService contentChatService;

  @MessageMapping("/contents/{contentId}/chat")
  public void chat(@Valid ContentChatSendRequest request,
      @DestinationVariable UUID contentId,
      @Header("simpSessionId") String sessionId,
      @AuthenticationPrincipal ModuPlyUserDetails userDetails) {

    UUID userId = userDetails.getUserDto().getId();
    contentChatService.sendChatMessage(request, contentId, userId, sessionId);
    log.info("실시간 채팅 전송: userId={}, contentId={}", userId, contentId);
  }
}
