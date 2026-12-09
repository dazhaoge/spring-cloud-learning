package com.learning.cloud.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

@Configuration
public class CommerceRabbitConfig {
  public static final String EXCHANGE = "commerce.events";
  public static final String RESERVE_QUEUE = "commerce.inventory.reserve.v1";
  public static final String COMMIT_QUEUE = "commerce.inventory.commit.v1";
  public static final String RELEASE_QUEUE = "commerce.inventory.release.v1";
  public static final String DEAD_LETTER_EXCHANGE = "commerce.dead-letter";

  @Bean TopicExchange commerceExchange() { return new TopicExchange(EXCHANGE, true, false); }
  @Bean Queue reserveQueue() { return deadLetterQueue(RESERVE_QUEUE); }
  @Bean Queue commitQueue() { return deadLetterQueue(COMMIT_QUEUE); }
  @Bean Queue releaseQueue() { return deadLetterQueue(RELEASE_QUEUE); }
  @Bean org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange() {
    return new org.springframework.amqp.core.DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
  }
  @Bean Queue reserveDlq() { return new Queue(RESERVE_QUEUE + ".dlq", true); }
  @Bean Queue commitDlq() { return new Queue(COMMIT_QUEUE + ".dlq", true); }
  @Bean Queue releaseDlq() { return new Queue(RELEASE_QUEUE + ".dlq", true); }
  @Bean Binding reserveDlqBinding(@Qualifier("reserveDlq") Queue queue, org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(queue).to(commerceDeadLetterExchange).with(RESERVE_QUEUE + ".dlq");
  }
  @Bean Binding commitDlqBinding(@Qualifier("commitDlq") Queue queue, org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(queue).to(commerceDeadLetterExchange).with(COMMIT_QUEUE + ".dlq");
  }
  @Bean Binding releaseDlqBinding(@Qualifier("releaseDlq") Queue queue, org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(queue).to(commerceDeadLetterExchange).with(RELEASE_QUEUE + ".dlq");
  }
  @Bean Binding reserveBinding(@Qualifier("reserveQueue") Queue reserveQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(reserveQueue).to(commerceExchange).with("inventory.reserve.v1");
  }
  @Bean Binding commitBinding(@Qualifier("commitQueue") Queue commitQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(commitQueue).to(commerceExchange).with("inventory.commit.v1");
  }
  @Bean Binding releaseBinding(@Qualifier("releaseQueue") Queue releaseQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(releaseQueue).to(commerceExchange).with("inventory.release.v1");
  }
  private Queue deadLetterQueue(String name) {
    return new Queue(name, true, false, false, java.util.Map.of(
        "x-dead-letter-exchange", DEAD_LETTER_EXCHANGE, "x-dead-letter-routing-key", name + ".dlq",
        "x-max-length", 100000, "x-overflow", "reject-publish"));
  }
}
