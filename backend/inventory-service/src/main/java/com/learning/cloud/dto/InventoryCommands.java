package com.learning.cloud.dto;

import java.util.List;

/** Versioned JSON contracts carried by RabbitMQ. Commands are repeatable by eventId/orderNo. */
public final class InventoryCommands {
  private InventoryCommands() {}
  public record Line(long productId, int quantity) {}
  public record Reserve(String eventId, String orderNo, List<Line> items) {}
  public record OrderAction(String eventId, String orderNo) {}
  public record Result(String eventId, String orderNo, boolean reserved, String reason) {}
  public record Stock(long productId, int total, int available, int reserved, int sold, long version) {}
  public record Initialize(long productId, int initialStock) {}
}
