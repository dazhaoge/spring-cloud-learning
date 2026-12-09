package com.learning.cloud.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.dto.PaymentCommands;
import com.learning.cloud.entity.PaymentOutbox;
import com.learning.cloud.mapper.PaymentMapper;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PaymentOutboxRelay {
  private final PaymentMapper mapper;
  private final RabbitTemplate rabbit;
  private final ObjectMapper json;
  public PaymentOutboxRelay(PaymentMapper mapper, RabbitTemplate rabbit, ObjectMapper json) {
    this.mapper = mapper;
    this.rabbit = rabbit;
    this.json = json;
  }
  @Scheduled(fixedDelayString = "${app.payment.outbox-delay-ms:500}")
  public void publishPending() {
    for (PaymentOutbox record : mapper.pendingOutbox()) {
      if (mapper.claimOutbox(record.id()) != 1) continue;
      try {
        PaymentCommands.Event payload = json.readValue(record.payload(), PaymentCommands.Event.class);
        CorrelationData correlation = new CorrelationData(record.eventId());
        rabbit.convertAndSend("commerce.events", record.eventType(), payload, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
        if (!confirm.isAck() || correlation.getReturned() != null) throw new IllegalStateException("RabbitMQ 未确认支付事件路由");
        mapper.markPublished(record.id());
      } catch (Exception exception) {
        String error = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        mapper.markRetry(record.id(), error.substring(0, Math.min(error.length(), 450)));
      }
    }
  }
}
