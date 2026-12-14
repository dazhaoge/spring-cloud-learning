package com.learning.cloud.config;

import com.learning.cloud.websocket.NotificationHandshakeInterceptor;
import com.learning.cloud.websocket.NotificationWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class NotificationWebSocketConfiguration implements WebSocketConfigurer {
  private final NotificationWebSocketHandler handler;
  private final NotificationHandshakeInterceptor interceptor;
  private final String[] allowedOrigins;

  public NotificationWebSocketConfiguration(NotificationWebSocketHandler handler,
      NotificationHandshakeInterceptor interceptor,
      @Value("${app.websocket.allowed-origins}") String[] allowedOrigins) {
    this.handler = handler;
    this.interceptor = interceptor;
    this.allowedOrigins = allowedOrigins;
  }

  @Override
  public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
    registry.addHandler(handler, "/ws/notifications")
        .addInterceptors(interceptor).setAllowedOrigins(allowedOrigins);
  }
}
