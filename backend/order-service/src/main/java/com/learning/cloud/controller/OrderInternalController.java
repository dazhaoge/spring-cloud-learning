package com.learning.cloud.controller;

import com.learning.cloud.dto.OrderCommands;
import com.learning.cloud.entity.CommerceOrder;
import com.learning.cloud.service.OrderWorkflowService;
import com.learning.cloud.web.InternalApiToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/orders")
public class OrderInternalController {
  private final OrderWorkflowService workflow;
  private final InternalApiToken token;
  public OrderInternalController(OrderWorkflowService workflow, InternalApiToken token) {
    this.workflow = workflow;
    this.token = token;
  }
  @GetMapping("/{orderNo}/payment-context")
  public OrderCommands.PaymentContext paymentContext(@PathVariable String orderNo,
      @RequestHeader("X-Internal-Token") String internalToken) {
    token.require(internalToken);
    CommerceOrder order = workflow.requireOrder(orderNo);
    return new OrderCommands.PaymentContext(orderNo, order.getUsername(), order.getTotalAmount(),
        order.getStatus(), order.getPaymentDeadline(), order.getPaymentRequestKey());
  }
  @PostMapping("/{orderNo}/begin-payment")
  public OrderCommands.BeginPaymentResult beginPayment(@PathVariable String orderNo,
      @RequestParam String username, @RequestParam String idempotencyKey,
      @RequestHeader("X-Internal-Token") String internalToken) {
    token.require(internalToken);
    return workflow.beginPayment(orderNo, username, idempotencyKey);
  }
}
