package com.learning.cloud.websocket;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/** Keeps only live sessions in memory; the MySQL inbox remains the durable source of truth. */
@Component
public class NotificationSessionRegistry {
  private static final Logger log = LoggerFactory.getLogger(NotificationSessionRegistry.class);
  private final ConcurrentHashMap<String, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

  public void add(String username, WebSocketSession session) {
    sessions.computeIfAbsent(username, ignored -> ConcurrentHashMap.newKeySet()).add(session);
    log.info("WebSocket connected username={} sessionId={}", username, session.getId());
  }

  public void remove(String username, WebSocketSession session) {
    Set<WebSocketSession> userSessions = sessions.get(username);
    if (userSessions == null) return;
    userSessions.remove(session);
    if (userSessions.isEmpty()) sessions.remove(username, userSessions);
  }

  public void send(String username, String payload) {
    Set<WebSocketSession> userSessions = sessions.get(username);
    if (userSessions == null) return;
    for (WebSocketSession session : userSessions) {
      try {
        if (session.isOpen()) session.sendMessage(new TextMessage(payload));
        else remove(username, session);
      } catch (IOException | IllegalStateException exception) {
        remove(username, session);
        log.debug("WebSocket notification delivery failed username={} sessionId={}", username, session.getId(), exception);
      }
    }
  }
}
