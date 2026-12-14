package com.learning.cloud.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class OrderCommands {
  private OrderCommands() {}
  public record CartLine(long productId, int quantity, String lineToken) {}
  public record ProductQuote(long id, String sku, String name, String description,
      BigDecimal price, long priceVersion, String status) {}
  public record InventoryLine(long productId, int quantity) {}
  public record ReserveInventory(String eventId, String orderNo, List<InventoryLine> items) {}
  public record InventoryResult(String eventId, String orderNo, boolean reserved, String reason) {}
  public record OrderAction(String eventId, String orderNo) {}
  public record CartClear(String eventId, String username, List<CartLine> items) {}
  public record PaymentResult(String eventId, String orderNo, String paymentNo, boolean paid, String reason) {}
  public record PaymentContext(String orderNo, String username, BigDecimal amount,
      String status, LocalDateTime deadline, String paymentRequestKey) {}
  public record PaymentRequest(String eventId, String orderNo, String username, String idempotencyKey) {}
  public record BeginPaymentResult(boolean accepted, String status, String reason) {}
  public record NotificationPush(String eventId, String username, String title,
      String message, String link) {}
}
