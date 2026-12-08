package com.learning.cloud.dto;

import java.math.BigDecimal;

/** Outbox 发布的账户快照；version 可阻止乱序事件覆盖更新的投影。 */
public record WalletTransferEvent(String eventId, long transferId,
    AccountSnapshot from, AccountSnapshot to) {
  public record AccountSnapshot(String accountNo, BigDecimal balance, long version) {}
}
