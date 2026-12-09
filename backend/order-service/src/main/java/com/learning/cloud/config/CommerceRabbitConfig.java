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
  public static final String INVENTORY_RESULT_QUEUE = "commerce.order.inventory-result.v1";
  public static final String PAYMENT_RESULT_QUEUE = "commerce.order.payment-result.v1";
  public static final String DEAD_LETTER_EXCHANGE = "commerce.dead-letter";
  @Bean TopicExchange commerceExchange() { return new TopicExchange(EXCHANGE, true, false); }
  @Bean Queue inventoryResultQueue() { return deadLetterQueue(INVENTORY_RESULT_QUEUE, INVENTORY_RESULT_QUEUE + ".dlq"); }
  @Bean Queue paymentResultQueue() { return deadLetterQueue(PAYMENT_RESULT_QUEUE, PAYMENT_RESULT_QUEUE + ".dlq"); }
  @Bean org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange() {
    return new org.springframework.amqp.core.DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
  }
  @Bean Queue inventoryResultDlq() { return new Queue(INVENTORY_RESULT_QUEUE + ".dlq", true); }
  @Bean Queue paymentResultDlq() { return new Queue(PAYMENT_RESULT_QUEUE + ".dlq", true); }
  @Bean Binding inventoryResultDlqBinding(@Qualifier("inventoryResultDlq") Queue queue,
      org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(queue).to(commerceDeadLetterExchange).with(INVENTORY_RESULT_QUEUE + ".dlq");
  }
  @Bean Binding paymentResultDlqBinding(@Qualifier("paymentResultDlq") Queue queue,
      org.springframework.amqp.core.DirectExchange commerceDeadLetterExchange) {
    return BindingBuilder.bind(queue).to(commerceDeadLetterExchange).with(PAYMENT_RESULT_QUEUE + ".dlq");
  }
  @Bean Binding reservedBinding(@Qualifier("inventoryResultQueue") Queue inventoryResultQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(inventoryResultQueue).to(commerceExchange).with("inventory.reserved.v1");
  }
  @Bean Binding rejectedBinding(@Qualifier("inventoryResultQueue") Queue inventoryResultQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(inventoryResultQueue).to(commerceExchange).with("inventory.rejected.v1");
  }
  @Bean Binding paymentSucceededBinding(@Qualifier("paymentResultQueue") Queue paymentResultQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(paymentResultQueue).to(commerceExchange).with("payment.succeeded.v1");
  }
  @Bean Binding paymentFailedBinding(@Qualifier("paymentResultQueue") Queue paymentResultQueue, TopicExchange commerceExchange) {
    return BindingBuilder.bind(paymentResultQueue).to(commerceExchange).with("payment.failed.v1");
  }
  private Queue deadLetterQueue(String name, String routingKey) {
    return new Queue(name, true, false, false,
        java.util.Map.of("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE,
            "x-dead-letter-routing-key", routingKey, "x-max-length", 100000,
            "x-overflow", "reject-publish"));
  }
}
