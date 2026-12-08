package com.learning.cloud.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.config.WalletEventsConfig;
import com.learning.cloud.dto.WalletTransferEvent;
import com.learning.cloud.mapper.WalletTransactionMapper;
import com.learning.cloud.mapper.WalletTransactionMapper.OutboxRecord;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Outbox 定时投递：只有收到 RabbitMQ Publisher Confirm ACK 才标记已发布。 */
@Component
public class WalletOutboxRelay {
  private static final Logger log = LoggerFactory.getLogger(WalletOutboxRelay.class);
  private final WalletTransactionMapper mapper;
  private final RabbitTemplate rabbit;
  private final ObjectMapper json;

  public WalletOutboxRelay(WalletTransactionMapper mapper, RabbitTemplate rabbit, ObjectMapper json) {
    this.mapper = mapper; this.rabbit = rabbit; this.json = json;
  }

  @Scheduled(fixedDelayString = "${app.wallet.outbox-delay-ms:1000}")
  public void publishPending() {
    mapper.recoverStuckOutbox();
    for (OutboxRecord row : mapper.findPendingOutbox()) {
      if (mapper.claimOutbox(row.id()) != 1) continue;
      try {
        WalletTransferEvent event = json.readValue(row.payload(), WalletTransferEvent.class);
        CorrelationData confirmation = new CorrelationData(row.eventId());
        rabbit.convertAndSend(WalletEventsConfig.EXCHANGE, WalletEventsConfig.ROUTING_KEY, event, confirmation);
        CorrelationData.Confirm confirm = confirmation.getFuture().get(5, TimeUnit.SECONDS);
        if (confirm.isAck() && confirmation.getReturned() == null) mapper.markOutboxPublished(row.id());
        else throw new IllegalStateException("RabbitMQ NACK: " + confirm.getReason());
      } catch (Exception ex) {
        mapper.releaseOutbox(row.id());
        log.warn("钱包 Outbox 投递失败，稍后重试 eventId={}", row.eventId(), ex);
      }
    }
  }
}
