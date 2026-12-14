package com.learning.cloud.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.config.CommerceRabbitConfig;
import com.learning.cloud.dto.OrderCommands;
import com.learning.cloud.entity.OrderOutbox;
import com.learning.cloud.mapper.CommerceOrderMapper;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Outbox rows are claimed atomically and only marked published after broker confirm and routing success. */
@Component
public class OrderOutboxRelay {
  private final CommerceOrderMapper mapper;
  private final RabbitTemplate rabbit;
  private final ObjectMapper json;
  public OrderOutboxRelay(CommerceOrderMapper mapper, RabbitTemplate rabbit, ObjectMapper json) {
    this.mapper = mapper;
    this.rabbit = rabbit;
    this.json = json;
  }
  @Scheduled(fixedDelayString = "${app.order.outbox-delay-ms:500}")
  public void publishPending() {
    for (OrderOutbox record : mapper.pendingOutbox()) {
      if (mapper.claimOutbox(record.id()) != 1) continue;
      try {
        Object payload = switch (record.eventType()) {
          case "inventory.reserve.v1" -> json.readValue(record.payload(), OrderCommands.ReserveInventory.class);
          case "inventory.commit.v1", "inventory.release.v1" -> json.readValue(record.payload(), OrderCommands.OrderAction.class);
          case "cart.clear.v2" -> json.readValue(record.payload(), OrderCommands.CartClear.class);
          case "payment.requested.v1" -> json.readValue(record.payload(), OrderCommands.PaymentRequest.class);
          case "notification.push.v1" -> json.readValue(record.payload(), OrderCommands.NotificationPush.class);
          default -> throw new IllegalArgumentException("未知订单 Outbox 事件：" + record.eventType());
        };
        CorrelationData correlation = new CorrelationData(record.eventId());
        rabbit.convertAndSend(CommerceRabbitConfig.EXCHANGE, record.eventType(), payload, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
        if (!confirm.isAck() || correlation.getReturned() != null) throw new IllegalStateException("RabbitMQ 未确认事件路由");
        mapper.markPublished(record.id());
      } catch (Exception exception) {
        String error = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        mapper.markRetry(record.id(), error.substring(0, Math.min(error.length(), 450)));
      }
    }
  }
}
