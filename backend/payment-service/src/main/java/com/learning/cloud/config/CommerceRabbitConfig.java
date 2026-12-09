package com.learning.cloud.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

@Configuration
public class CommerceRabbitConfig {
  public static final String PAYMENT_REQUEST_QUEUE = "commerce.payment.request.v1";
  public static final String PAYMENT_REQUEST_DLQ = "commerce.payment.request.dlq";
  @Bean TopicExchange commerceExchange() { return new TopicExchange("commerce.events", true, false); }
  @Bean Queue paymentRequestQueue() {
    return new Queue(PAYMENT_REQUEST_QUEUE, true, false, false,
        java.util.Map.of("x-dead-letter-exchange", "commerce.dead-letter",
            "x-dead-letter-routing-key", PAYMENT_REQUEST_DLQ, "x-max-length", 100000,
            "x-overflow", "reject-publish"));
  }
  @Bean Queue paymentRequestDeadLetterQueue() { return new Queue(PAYMENT_REQUEST_DLQ, true); }
  @Bean org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange() {
    return new org.springframework.amqp.core.DirectExchange("commerce.dead-letter", true, false);
  }
  @Bean Binding paymentRequestBinding(@Qualifier("paymentRequestQueue") Queue paymentRequestQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(paymentRequestQueue).to(commerceExchange).with("payment.requested.v1");
  }
  @Bean Binding paymentRequestDeadLetterBinding(@Qualifier("paymentRequestDeadLetterQueue") Queue paymentRequestDeadLetterQueue,
      org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(paymentRequestDeadLetterQueue).to(commerceDeadLetterExchange).with(PAYMENT_REQUEST_DLQ);
  }
}
