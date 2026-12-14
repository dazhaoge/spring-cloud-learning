package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.dto.OrderCommands;
import com.learning.cloud.entity.CommerceOrder;
import com.learning.cloud.mapper.CommerceOrderMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.server.ResponseStatusException;

/** Owns order state transitions and persists cross-service commands in the local outbox. */
@Service
public class OrderWorkflowService {
  private final CommerceOrderMapper mapper;
  private final ObjectMapper json;
  private final Duration paymentTimeout;

  public OrderWorkflowService(CommerceOrderMapper mapper, ObjectMapper json,
      @Value("${app.order.payment-timeout:PT15M}") Duration paymentTimeout) {
    this.mapper = mapper;
    this.json = json;
    this.paymentTimeout = paymentTimeout;
  }

  @Transactional
  public void inventoryResult(OrderCommands.InventoryResult result) {
    if (mapper.markProcessed(result.eventId()) == 0) return;
    CommerceOrder order = mapper.findByOrderNo(result.orderNo());
    if (order == null) return;
    if ("PENDING_INVENTORY".equals(order.getStatus())) {
      if (result.reserved()) {
        transition(order, "PENDING_PAYMENT", LocalDateTime.now().plus(paymentTimeout), "库存已预留，等待用户付款");
        writeCartClear(order);
      } else {
        transition(order, "REJECTED", null, result.reason() == null ? "库存预留失败" : result.reason());
      }
    } else if ("CANCELLED".equals(order.getStatus()) && result.reserved()) {
      writeAction("inventory.release.v1", order.getOrderNo(), "order-release:" + order.getOrderNo());
    }
  }

  @Transactional
  public OrderCommands.BeginPaymentResult beginPayment(String orderNo, String username, String idempotencyKey) {
    CommerceOrder order = requireOrder(orderNo);
    if (!order.getUsername().equals(username)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
    if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key 必须为 1 到 100 个字符");
    }
    CommerceOrder paymentKeyOwner = mapper.findByPaymentKey(username, idempotencyKey);
    if (paymentKeyOwner != null) {
      if (orderNo.equals(paymentKeyOwner.getOrderNo()) && "PAYMENT_PROCESSING".equals(paymentKeyOwner.getStatus())) {
        return new OrderCommands.BeginPaymentResult(true, paymentKeyOwner.getStatus(), "同一支付请求已在处理中");
      }
      return new OrderCommands.BeginPaymentResult(false, paymentKeyOwner.getStatus(), "Idempotency-Key 已用于其他订单");
    }
    if ("PAYMENT_PROCESSING".equals(order.getStatus())) {
      if (idempotencyKey.equals(order.getPaymentRequestKey())) {
        return new OrderCommands.BeginPaymentResult(true, order.getStatus(), "同一支付请求已在处理中");
      }
      return new OrderCommands.BeginPaymentResult(false, order.getStatus(), "订单已有另一个支付请求正在处理中");
    }
    if (!"PENDING_PAYMENT".equals(order.getStatus()) || order.getPaymentDeadline() == null
        || !order.getPaymentDeadline().isAfter(LocalDateTime.now())) {
      return new OrderCommands.BeginPaymentResult(false, order.getStatus(), "订单当前不能支付");
    }
    int changed;
    try {
      changed = mapper.beginPayment(orderNo, idempotencyKey);
    } catch (DuplicateKeyException duplicate) {
      return new OrderCommands.BeginPaymentResult(false, order.getStatus(), "Idempotency-Key 已用于其他订单");
    }
    if (changed != 1) {
      CommerceOrder latest = requireOrder(orderNo);
      return new OrderCommands.BeginPaymentResult(false, latest.getStatus(), "订单状态已经变化");
    }
    mapper.insertHistory(orderNo, "PENDING_PAYMENT", "PAYMENT_PROCESSING", "支付服务开始处理");
    writePaymentRequest(order, idempotencyKey);
    return new OrderCommands.BeginPaymentResult(true, "PAYMENT_PROCESSING", "支付处理中");
  }

  @Transactional
  public void paymentResult(OrderCommands.PaymentResult result) {
    if (mapper.markProcessed(result.eventId()) == 0) return;
    CommerceOrder order = mapper.findByOrderNo(result.orderNo());
    if (order == null || !"PAYMENT_PROCESSING".equals(order.getStatus())) return;
    if (result.paid()) {
      transition(order, "PAID", order.getPaymentDeadline(), "支付成功 " + result.paymentNo());
      writeAction("inventory.commit.v1", order.getOrderNo(), "order-commit:" + order.getOrderNo());
    } else if (order.getPaymentDeadline() != null && order.getPaymentDeadline().isAfter(LocalDateTime.now())) {
      transition(order, "PENDING_PAYMENT", order.getPaymentDeadline(), "支付失败，可在期限内重试");
    } else {
      transition(order, "CANCELLED", order.getPaymentDeadline(), "支付失败且付款期限已过");
      writeAction("inventory.release.v1", order.getOrderNo(), "order-release:" + order.getOrderNo());
    }
  }

  @Transactional
  public void expireIfDue(String orderNo) {
    CommerceOrder order = mapper.findByOrderNo(orderNo);
    if (order == null || !"PENDING_PAYMENT".equals(order.getStatus())
        || order.getPaymentDeadline() == null || order.getPaymentDeadline().isAfter(LocalDateTime.now())) return;
    if (mapper.transition(orderNo, "PENDING_PAYMENT", "CANCELLED", order.getPaymentDeadline()) == 1) {
      mapper.insertHistory(orderNo, "PENDING_PAYMENT", "CANCELLED", "超过付款期限自动取消");
      mapper.releaseActiveCheckout(order.getUsername(), orderNo);
      writeNotification(order, "CANCELLED", "超过付款期限自动取消");
      writeAction("inventory.release.v1", orderNo, "order-release:" + orderNo);
    }
  }

  @Transactional
  public void cancelByUser(String orderNo, String username) {
    CommerceOrder order = requireOrder(orderNo);
    if (!order.getUsername().equals(username)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
    if (mapper.transition(orderNo, "PENDING_PAYMENT", "CANCELLED", order.getPaymentDeadline()) != 1) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "仅待付款订单可以取消");
    }
    mapper.insertHistory(orderNo, "PENDING_PAYMENT", "CANCELLED", "用户主动取消");
    mapper.releaseActiveCheckout(username, orderNo);
    writeNotification(order, "CANCELLED", "订单已由用户取消");
    writeAction("inventory.release.v1", orderNo, "order-release:" + orderNo);
  }

  public CommerceOrder requireOrder(String orderNo) {
    CommerceOrder order = mapper.findByOrderNo(orderNo);
    if (order == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
    return order;
  }

  private void transition(CommerceOrder order, String target, LocalDateTime deadline, String reason) {
    String previous = order.getStatus();
    if (mapper.transition(order.getOrderNo(), previous, target, deadline) == 1) {
      mapper.insertHistory(order.getOrderNo(), previous, target, reason);
      writeNotification(order, target, reason);
      if ("PAID".equals(target) || "CANCELLED".equals(target) || "REJECTED".equals(target)) {
        mapper.releaseActiveCheckout(order.getUsername(), order.getOrderNo());
      }
    }
  }

  private void writeNotification(CommerceOrder order, String status, String reason) {
    try {
      String title = switch (status) {
        case "PENDING_PAYMENT" -> "订单待付款";
        case "PAID" -> "支付成功";
        case "CANCELLED" -> "订单已取消";
        case "REJECTED" -> "下单失败";
        default -> "订单状态更新";
      };
      String eventId = "notification:" + UUID.randomUUID();
      var event = new OrderCommands.NotificationPush(eventId, order.getUsername(), title,
          reason + "（订单号：" + order.getOrderNo() + "）", "/examples/commerce");
      mapper.insertOutbox(eventId, "notification.push.v1", order.getOrderNo(), json.writeValueAsString(event));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("无法生成订单状态通知", exception);
    }
  }

  private void writeAction(String type, String orderNo, String eventId) {
    try {
      var event = new OrderCommands.OrderAction(eventId, orderNo);
      mapper.insertOutbox(eventId, type, orderNo, json.writeValueAsString(event));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("无法生成订单库存事件", exception);
    }
  }

  private void writeCartClear(CommerceOrder order) {
    try {
      var cartSnapshot = mapper.findItems(order.getOrderNo()).stream()
          .map(item -> new OrderCommands.CartLine(item.getProductId(), item.getQuantity(), item.getCartLineToken()))
          .toList();
      var event = new OrderCommands.CartClear("cart-clear:" + order.getOrderNo(), order.getUsername(), cartSnapshot);
      mapper.insertOutbox(event.eventId(), "cart.clear.v2", order.getOrderNo(), json.writeValueAsString(event));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("无法生成购物车清理事件", exception);
    }
  }

  private void writePaymentRequest(CommerceOrder order, String idempotencyKey) {
    try {
      String keyHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(idempotencyKey.getBytes(StandardCharsets.UTF_8))).substring(0, 24);
      String eventId = "payment-request:" + order.getOrderNo() + ":" + keyHash;
      var event = new OrderCommands.PaymentRequest(eventId, order.getOrderNo(), order.getUsername(), idempotencyKey);
      mapper.insertOutbox(eventId, "payment.requested.v1", order.getOrderNo(), json.writeValueAsString(event));
    } catch (Exception exception) {
      throw new IllegalStateException("无法持久化支付请求事件", exception);
    }
  }
}
