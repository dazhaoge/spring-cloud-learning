package com.learning.cloud.controller;

import com.learning.cloud.dto.PaymentCommands;
import com.learning.cloud.service.PaymentService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/store/payments")
public class PaymentController {
  private final PaymentService payments;
  public PaymentController(PaymentService payments) { this.payments = payments; }
  @PostMapping("/orders/{orderNo}")
  public PaymentCommands.PaymentVo pay(Authentication authentication, @PathVariable String orderNo,
      @RequestHeader("Idempotency-Key") String idempotencyKey) {
    return payments.pay(authentication.getName(), orderNo, idempotencyKey);
  }
  @GetMapping("/wallet")
  public PaymentCommands.WalletVo wallet(Authentication authentication) {
    return payments.wallet(authentication.getName());
  }
  @GetMapping("/wallet/ledger")
  public java.util.List<PaymentCommands.LedgerVo> ledger(Authentication authentication) {
    return payments.ledger(authentication.getName());
  }
}
