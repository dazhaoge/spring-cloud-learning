package com.learning.cloud.controller;

import com.learning.cloud.service.OrderCheckoutService;
import com.learning.cloud.service.OrderQueryService;
import com.learning.cloud.service.OrderWorkflowService;
import com.learning.cloud.vo.OrderVo;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/store/orders")
public class OrderController {
  private final OrderCheckoutService checkout;
  private final OrderQueryService queries;
  private final OrderWorkflowService workflow;
  public OrderController(OrderCheckoutService checkout, OrderQueryService queries, OrderWorkflowService workflow) {
    this.checkout = checkout;
    this.queries = queries;
    this.workflow = workflow;
  }
  /** 按当前购物车确认订单；客户端必须为一次用户动作复用同一个幂等键。 */
  @PostMapping
  public OrderVo confirmCart(Authentication authentication,
      @RequestHeader("Idempotency-Key") String idempotencyKey) {
    return checkout.confirmCart(authentication.getName(), idempotencyKey);
  }
  @GetMapping
  public List<OrderVo> list(Authentication authentication) { return queries.list(authentication.getName()); }
  @GetMapping("/{orderNo}")
  public OrderVo get(Authentication authentication, @PathVariable String orderNo) {
    return queries.get(authentication.getName(), orderNo);
  }
  @DeleteMapping("/{orderNo}")
  public void cancel(Authentication authentication, @PathVariable String orderNo) {
    workflow.cancelByUser(orderNo, authentication.getName());
  }
}
