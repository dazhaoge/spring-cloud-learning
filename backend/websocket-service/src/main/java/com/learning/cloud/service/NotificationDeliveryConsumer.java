package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.config.NotificationRabbitConfig;
import com.learning.cloud.dto.NotificationPushEvent;
import com.learning.cloud.vo.NotificationVo;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Saves every delivered notification before publishing a cluster-wide live hint. */
@Component
public class NotificationDeliveryConsumer {
  public static final String REDIS_CHANNEL = "websocket:notification:fanout";
  private final NotificationService notifications;
  private final StringRedisTemplate redis;
  private final ObjectMapper json;

  public NotificationDeliveryConsumer(NotificationService notifications,
      StringRedisTemplate redis, ObjectMapper json) {
    this.notifications = notifications;
    this.redis = redis;
    this.json = json;
  }

  @RabbitListener(queues = NotificationRabbitConfig.QUEUE)
  public void deliver(NotificationPushEvent event) {
    NotificationVo saved = notifications.save(event);
    try {
      redis.convertAndSend(REDIS_CHANNEL, json.writeValueAsString(new NotificationFanout(event.username(), saved)));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("无法序列化通知实时事件", exception);
    }
  }

  public record NotificationFanout(String username, NotificationVo notification) {}
}
