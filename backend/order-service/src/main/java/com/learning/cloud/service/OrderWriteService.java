package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.dto.OrderCommands;
import com.learning.cloud.entity.CommerceOrder;
import com.learning.cloud.mapper.CommerceOrderMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Persists the order snapshot and reserve command atomically in the order database. */
@Service
public class OrderWriteService {
  private final CommerceOrderMapper mapper;
  private final ObjectMapper json;

  public OrderWriteService(CommerceOrderMapper mapper, ObjectMapper json) {
    this.mapper = mapper;
    this.json = json;
  }

  @Transactional
  public CommerceOrder create(String username, String idempotencyKey, String requestHash,
      List<OrderCommands.CartLine> cart, List<OrderCommands.ProductQuote> quotes,
      BigDecimal totalAmount) {
    String orderNo = "L" + UUID.randomUUID().toString().replace("-", "").substring(0, 23).toUpperCase();
    CommerceOrder order = new CommerceOrder();
    order.setOrderNo(orderNo);
    order.setUsername(username);
    order.setIdempotencyKey(idempotencyKey);
    order.setRequestHash(requestHash);
    order.setTotalAmount(totalAmount);
    order.setStatus("PENDING_INVENTORY");
    mapper.insert(order);
    // Unique username key makes the open-checkout limit safe across concurrent tabs and service instances.
    mapper.claimActiveCheckout(username, orderNo);
    for (int index = 0; index < cart.size(); index++) {
      OrderCommands.CartLine line = cart.get(index);
      OrderCommands.ProductQuote quote = quotes.get(index);
      BigDecimal lineAmount = quote.price().multiply(BigDecimal.valueOf(line.quantity())).setScale(2);
      mapper.insertItem(orderNo, quote.id(), quote.sku(), quote.name(), quote.price(),
          quote.priceVersion(), line.quantity(), line.lineToken(), lineAmount);
    }
    mapper.insertHistory(orderNo, null, "PENDING_INVENTORY", "用户确认购物车订单");
    var event = new OrderCommands.ReserveInventory("order-reserve:" + orderNo, orderNo,
        cart.stream().map(line -> new OrderCommands.InventoryLine(line.productId(), line.quantity())).toList());
    try {
      mapper.insertOutbox(event.eventId(), "inventory.reserve.v1", orderNo, json.writeValueAsString(event));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("无法生成库存预留事件", exception);
    }
    return order;
  }
}
