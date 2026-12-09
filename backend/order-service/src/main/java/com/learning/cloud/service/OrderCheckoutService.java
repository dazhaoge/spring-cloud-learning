package com.learning.cloud.service;

import com.learning.cloud.client.CartClient;
import com.learning.cloud.client.ProductClient;
import com.learning.cloud.dto.OrderCommands;
import com.learning.cloud.entity.CommerceOrder;
import com.learning.cloud.mapper.CommerceOrderMapper;
import com.learning.cloud.vo.OrderVo;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderCheckoutService {
  private final CartClient carts;
  private final ProductClient products;
  private final CommerceOrderMapper orders;
  private final OrderWriteService writer;
  private final OrderQueryService queries;
  private final String internalToken;

  public OrderCheckoutService(CartClient carts, ProductClient products, CommerceOrderMapper orders,
      OrderWriteService writer, OrderQueryService queries,
      @Value("${app.internal-token:local-internal-token}") String internalToken) {
    this.carts = carts;
    this.products = products;
    this.orders = orders;
    this.writer = writer;
    this.queries = queries;
    this.internalToken = internalToken;
  }

  public OrderVo confirmCart(String username, String idempotencyKey) {
    if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key 必须为 1 到 100 个字符");
    }
    CommerceOrder previous = orders.findByIdempotency(username, idempotencyKey);
    List<OrderCommands.CartLine> cart = new ArrayList<>(carts.findForCheckout(username, internalToken));
    cart.sort(Comparator.comparingLong(OrderCommands.CartLine::productId));
    if (cart.isEmpty()) {
      if (previous != null) return queries.get(username, previous.getOrderNo());
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "购物车为空");
    }
    if (cart.size() > 20 || cart.stream().anyMatch(line -> line.quantity() < 1 || line.quantity() > 99)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "订单商品数量超过演示限制");
    }
    String requestHash = hash(cart);
    if (previous != null) return resolveDuplicate(previous, requestHash, username);
    List<OrderCommands.ProductQuote> quotes = cart.stream()
        .map(line -> products.quote(line.productId(), internalToken)).toList();
    BigDecimal total = BigDecimal.ZERO;
    for (int i = 0; i < cart.size(); i++) {
      total = total.add(quotes.get(i).price().multiply(BigDecimal.valueOf(cart.get(i).quantity())));
    }
    total = total.setScale(2);
    try {
      CommerceOrder order = writer.create(username, idempotencyKey, requestHash, cart, quotes, total);
      return queries.get(username, order.getOrderNo());
    } catch (DuplicateKeyException duplicate) {
      CommerceOrder concurrent = orders.findByIdempotency(username, idempotencyKey);
      if (concurrent != null) return resolveDuplicate(concurrent, requestHash, username);
      CommerceOrder active = orders.findActiveCheckout(username);
      if (active != null) {
        if (MessageDigest.isEqual(active.getRequestHash().getBytes(StandardCharsets.US_ASCII),
            requestHash.getBytes(StandardCharsets.US_ASCII))) {
          return queries.get(username, active.getOrderNo());
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT,
            "已有未完成订单；请先处理该订单，再确认当前购物车", duplicate);
      }
      throw duplicate;
    }
  }

  private OrderVo resolveDuplicate(CommerceOrder existing, String requestHash, String username) {
    if (!MessageDigest.isEqual(existing.getRequestHash().getBytes(StandardCharsets.US_ASCII),
        requestHash.getBytes(StandardCharsets.US_ASCII))) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency-Key 已用于不同购物车内容");
    }
    return queries.get(username, existing.getOrderNo());
  }

  private String hash(List<OrderCommands.CartLine> cart) {
    try {
      String canonical = cart.stream().map(line -> line.productId() + ":" + line.quantity() + ":" + line.lineToken())
          .reduce((left, right) -> left + "|" + right).orElse("");
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(canonical.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException("无法生成订单幂等摘要", exception);
    }
  }
}
