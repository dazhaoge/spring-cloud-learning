package com.learning.cloud.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CommerceCartRabbitConfig {
  public static final String CART_CLEAR_QUEUE = "commerce.cart.clear.v2";
  public static final String DEAD_LETTER_EXCHANGE = "commerce.dead-letter";
  @Bean TopicExchange commerceExchange() { return new TopicExchange("commerce.events", true, false); }
  @Bean Queue cartClearQueue() {
    return new Queue(CART_CLEAR_QUEUE, true, false, false,
        java.util.Map.of("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
            "x-dead-letter-routing-key", CART_CLEAR_QUEUE + ".dlq",
            "x-max-length", 100000, "x-overflow", "reject-publish"));
  }
  @Bean org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange() {
    return new org.springframework.amqp.core.DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
  }
  @Bean Queue cartClearDlq() { return new Queue(CART_CLEAR_QUEUE + ".dlq", true); }
  @Bean Binding cartClearDlqBinding(@org.springframework.beans.factory.annotation.Qualifier("cartClearDlq") Queue queue,
      org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(queue).to(commerceDeadLetterExchange).with(CART_CLEAR_QUEUE + ".dlq");
  }
  @Bean Binding cartClearBinding(@org.springframework.beans.factory.annotation.Qualifier("cartClearQueue") Queue cartClearQueue,
      TopicExchange commerceExchange) {
    return BindingBuilder.bind(cartClearQueue).to(commerceExchange).with("cart.clear.v2");
  }
}
