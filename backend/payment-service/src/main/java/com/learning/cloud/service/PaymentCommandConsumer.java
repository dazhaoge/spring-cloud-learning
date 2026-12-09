package com.learning.cloud.service;

import com.learning.cloud.config.CommerceRabbitConfig;
import com.learning.cloud.dto.PaymentCommands;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** MQ listener delegates to an idempotent local transaction; ACK follows a committed charge/outbox. */
@Component
public class PaymentCommandConsumer {
  private final PaymentService payments;

  public PaymentCommandConsumer(PaymentService payments) { this.payments = payments; }

  @RabbitListener(queues = CommerceRabbitConfig.PAYMENT_REQUEST_QUEUE)
  public void charge(PaymentCommands.PaymentRequest request) { payments.process(request); }
}
