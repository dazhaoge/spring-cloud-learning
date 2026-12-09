package com.learning.cloud.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.entity.InventoryOutbox;
import com.learning.cloud.dto.InventoryCommands;
import com.learning.cloud.mapper.InventoryMapper;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Only publishes committed outbox rows; a crash after broker confirm can duplicate, never lose, an event. */
@Component
public class InventoryOutboxRelay {
  private final InventoryMapper mapper;
  private final RabbitTemplate rabbit;
  private final ObjectMapper json;

  public InventoryOutboxRelay(InventoryMapper mapper, RabbitTemplate rabbit, ObjectMapper json) {
    this.mapper = mapper;
    this.rabbit = rabbit;
    this.json = json;
  }

  @Scheduled(fixedDelayString = "${app.inventory.outbox-delay-ms:500}")
  public void publishPending() {
    for (InventoryOutbox event : mapper.pendingOutbox()) {
      if (mapper.claimOutbox(event.getId()) != 1) continue;
      try {
        Object payload = switch (event.getEventType()) {
          case "inventory.reserved.v1", "inventory.rejected.v1" ->
              json.readValue(event.getPayload(), InventoryCommands.Result.class);
          case "inventory.commit.v1", "inventory.release.v1" ->
              json.readValue(event.getPayload(), InventoryCommands.OrderAction.class);
          default -> throw new IllegalArgumentException("未知库存 Outbox 事件：" + event.getEventType());
        };
        CorrelationData correlation = new CorrelationData(event.getEventId());
        rabbit.convertAndSend("commerce.events", event.getEventType(), payload, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
        if (!confirm.isAck() || correlation.getReturned() != null) {
          throw new IllegalStateException("RabbitMQ 未确认库存事件路由");
        }
        mapper.markPublished(event.getId());
      } catch (Exception exception) {
        mapper.markRetry(event.getId(), exception.getMessage() == null ? exception.getClass().getSimpleName()
            : exception.getMessage().substring(0, Math.min(450, exception.getMessage().length())));
      }
    }
  }
}
