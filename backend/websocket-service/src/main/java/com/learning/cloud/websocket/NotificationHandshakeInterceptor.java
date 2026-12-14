package com.learning.cloud.websocket;

import com.learning.cloud.service.WebSocketTicketService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class NotificationHandshakeInterceptor implements HandshakeInterceptor {
  private final WebSocketTicketService tickets;

  public NotificationHandshakeInterceptor(WebSocketTicketService tickets) {
    this.tickets = tickets;
  }

  @Override
  public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
      WebSocketHandler handler, Map<String, Object> attributes) {
    String ticket = UriComponentsBuilder.fromUri(request.getURI()).build()
        .getQueryParams().getFirst("ticket");
    String username = tickets.consume(ticket);
    if (username == null || username.isBlank()) {
      response.setStatusCode(HttpStatus.UNAUTHORIZED);
      return false;
    }
    attributes.put("username", username);
    return true;
  }

  @Override
  public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
      WebSocketHandler handler, Exception exception) {}
}
