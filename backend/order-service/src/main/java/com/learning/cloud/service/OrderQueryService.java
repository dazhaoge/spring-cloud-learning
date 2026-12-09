package com.learning.cloud.service;

import com.learning.cloud.entity.CommerceOrder;
import com.learning.cloud.entity.CommerceOrderItem;
import com.learning.cloud.mapper.CommerceOrderMapper;
import com.learning.cloud.vo.OrderItemVo;
import com.learning.cloud.vo.OrderVo;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderQueryService {
  private final CommerceOrderMapper mapper;
  public OrderQueryService(CommerceOrderMapper mapper) { this.mapper = mapper; }

  public List<OrderVo> list(String username) {
    return mapper.findRecent(username).stream().map(this::toVo).toList();
  }

  public OrderVo get(String username, String orderNo) {
    CommerceOrder order = mapper.findByOrderNo(orderNo);
    if (order == null || !username.equals(order.getUsername())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
    }
    return toVo(order);
  }

  public OrderVo getInternal(String orderNo) {
    CommerceOrder order = mapper.findByOrderNo(orderNo);
    if (order == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
    return toVo(order);
  }

  public CommerceOrder requireOwned(String username, String orderNo) {
    CommerceOrder order = mapper.findByOrderNo(orderNo);
    if (order == null || !username.equals(order.getUsername())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
    }
    return order;
  }

  private OrderVo toVo(CommerceOrder order) {
    List<OrderItemVo> items = mapper.findItems(order.getOrderNo()).stream().map(this::toItemVo).toList();
    return new OrderVo(order.getOrderNo(), order.getStatus(), order.getTotalAmount(),
        order.getPaymentDeadline(), order.getCreatedAt(), items);
  }

  private OrderItemVo toItemVo(CommerceOrderItem item) {
    return new OrderItemVo(item.getProductId(), item.getSkuSnapshot(), item.getNameSnapshot(),
        item.getPriceSnapshot(), item.getQuantity(), item.getLineAmount());
  }
}
