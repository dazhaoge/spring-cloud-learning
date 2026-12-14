package com.learning.cloud.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

@Configuration
public class NotificationRabbitConfig {
  public static final String EXCHANGE = "commerce.events";
  public static final String QUEUE = "websocket.notification.push.v1";
  public static final String DEAD_EXCHANGE = "commerce.dead-letter";

  @Bean TopicExchange commerceExchange() { return new TopicExchange(EXCHANGE, true, false); }
  @Bean org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange() {
    return new org.springframework.amqp.core.DirectExchange(DEAD_EXCHANGE, true, false);
  }
  @Bean Queue notificationQueue() {
    return new Queue(QUEUE, true, false, false, java.util.Map.of(
        "x-dead-letter-exchange", DEAD_EXCHANGE,
        "x-dead-letter-routing-key", QUEUE + ".dlq",
        "x-max-length", 100000,
        "x-overflow", "reject-publish"));
  }
  @Bean Queue notificationDeadLetterQueue() { return new Queue(QUEUE + ".dlq", true); }
  @Bean Binding notificationBinding(@Qualifier("notificationQueue") Queue notificationQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(notificationQueue).to(commerceExchange).with("notification.push.v1");
  }
  @Bean Binding notificationDeadLetterBinding(@Qualifier("notificationDeadLetterQueue") Queue notificationDeadLetterQueue,
      org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(notificationDeadLetterQueue).to(commerceDeadLetterExchange).with(QUEUE + ".dlq");
  }
}
