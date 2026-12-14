package com.learning.cloud.websocket;

import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class NotificationWebSocketHandler extends TextWebSocketHandler {
  private final NotificationSessionRegistry sessions;

  public NotificationWebSocketHandler(NotificationSessionRegistry sessions) {
    this.sessions = sessions;
  }

  @Override
  public void afterConnectionEstablished(WebSocketSession session) throws IOException {
    Object username = session.getAttributes().get("username");
    if (username instanceof String value) sessions.add(value, session);
    else session.close(CloseStatus.NOT_ACCEPTABLE.withReason("缺少用户身份"));
  }

  @Override
  public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
    Object username = session.getAttributes().get("username");
    if (username instanceof String value) sessions.remove(value, session);
  }
}
