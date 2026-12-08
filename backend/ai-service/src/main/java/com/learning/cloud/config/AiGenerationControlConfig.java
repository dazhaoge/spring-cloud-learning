package com.learning.cloud.config;

import com.learning.cloud.service.AiGenerationStopListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class AiGenerationControlConfig {
  public static final String STOP_CHANNEL = "ai:generation:stop";

  @Bean
  RedisMessageListenerContainer aiGenerationControlListenerContainer(
      RedisConnectionFactory connectionFactory, AiGenerationStopListener stopListener) {
    RedisMessageListenerContainer container = new RedisMessageListenerContainer();
    container.setConnectionFactory(connectionFactory);
    container.addMessageListener(stopListener, new ChannelTopic(STOP_CHANNEL));
    return container;
  }
}
