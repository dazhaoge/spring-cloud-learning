package com.learning.cloud.client;

import com.learning.cloud.dto.PaymentCommands;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "order-service")
public interface OrderClient {
  @GetMapping("/internal/orders/{orderNo}/payment-context")
  PaymentCommands.OrderContext paymentContext(@PathVariable("orderNo") String orderNo,
      @RequestHeader("X-Internal-Token") String token);

  @PostMapping("/internal/orders/{orderNo}/begin-payment")
  PaymentCommands.BeginPaymentResult beginPayment(@PathVariable("orderNo") String orderNo,
      @RequestParam("username") String username, @RequestParam("idempotencyKey") String idempotencyKey,
      @RequestHeader("X-Internal-Token") String token);
}
