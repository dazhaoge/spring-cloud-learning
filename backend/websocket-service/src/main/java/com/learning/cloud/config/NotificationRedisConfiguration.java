package com.learning.cloud.config;

import com.learning.cloud.service.NotificationDeliveryConsumer;
import com.learning.cloud.websocket.NotificationRedisSubscriber;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class NotificationRedisConfiguration {
  @Bean RedisMessageListenerContainer notificationRedisListenerContainer(
      RedisConnectionFactory factory, NotificationRedisSubscriber subscriber) {
    RedisMessageListenerContainer container = new RedisMessageListenerContainer();
    container.setConnectionFactory(factory);
    container.addMessageListener(subscriber,
        new ChannelTopic(NotificationDeliveryConsumer.REDIS_CHANNEL));
    return container;
  }
}
