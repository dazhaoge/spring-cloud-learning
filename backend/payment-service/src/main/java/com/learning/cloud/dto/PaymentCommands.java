package com.learning.cloud.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class PaymentCommands {
  private PaymentCommands() {}
  public record OrderContext(String orderNo, String username, BigDecimal amount,
      String status, LocalDateTime deadline, String paymentRequestKey) {}
  public record BeginPaymentResult(boolean accepted, String status, String reason) {}
  public record Event(String eventId, String orderNo, String paymentNo, boolean paid, String reason) {}
  public record PaymentRequest(String eventId, String orderNo, String username, String idempotencyKey) {}
  public record PaymentVo(String paymentNo, String orderNo, BigDecimal amount, String status,
      String message, boolean duplicateRequest) {}
  public record WalletVo(String accountNo, String ownerName, BigDecimal balance, long version) {}
  public record LedgerVo(String paymentNo, String accountNo, String entryType,
      BigDecimal amount, LocalDateTime createdAt) {}
}
