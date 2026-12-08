package com.learning.cloud.service;

import com.learning.cloud.config.WalletEventsConfig;
import com.learning.cloud.dto.WalletTransferEvent;
import com.learning.cloud.mapper.WalletTransactionMapper;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 幂等地更新异步余额投影；余额主账仍以 wallet_account 为准。 */
@Component
public class WalletProjectionConsumer {
  private final WalletTransactionMapper mapper;

  public WalletProjectionConsumer(WalletTransactionMapper mapper) { this.mapper = mapper; }

  @RabbitListener(queues = WalletEventsConfig.QUEUE, containerFactory = "walletProjectionListenerFactory")
  @Transactional
  public void apply(WalletTransferEvent event) {
    if (mapper.markEventProcessed(event.eventId()) == 0) return;
    mapper.upsertProjection(event.from().accountNo(), event.from().balance(), event.from().version());
    mapper.upsertProjection(event.to().accountNo(), event.to().balance(), event.to().version());
  }
}
