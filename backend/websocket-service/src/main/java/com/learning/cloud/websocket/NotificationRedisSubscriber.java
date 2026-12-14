package com.learning.cloud.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.service.NotificationDeliveryConsumer.NotificationFanout;
import java.util.Map;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationRedisSubscriber implements MessageListener {
  private final ObjectMapper json;
  private final NotificationSessionRegistry sessions;

  public NotificationRedisSubscriber(ObjectMapper json, NotificationSessionRegistry sessions) {
    this.json = json;
    this.sessions = sessions;
  }

  @Override
  public void onMessage(Message message, byte[] pattern) {
    try {
      NotificationFanout envelope = json.readValue(message.getBody(), NotificationFanout.class);
      String payload = json.writeValueAsString(Map.of("type", "notification", "data", envelope.notification()));
      sessions.send(envelope.username(), payload);
    } catch (Exception exception) {
      throw new IllegalStateException("无法读取通知实时事件", exception);
    }
  }

}
