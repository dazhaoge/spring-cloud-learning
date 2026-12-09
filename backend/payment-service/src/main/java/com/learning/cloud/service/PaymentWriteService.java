package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.dto.PaymentCommands;
import com.learning.cloud.entity.PaymentTransaction;
import com.learning.cloud.mapper.PaymentMapper;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Wallet debit, merchant credit, immutable double-entry rows, payment state and outbox commit together. */
@Service
public class PaymentWriteService {
  private static final String MERCHANT_ACCOUNT = "merchant:learning";
  private final PaymentMapper mapper;
  private final ObjectMapper json;
  public PaymentWriteService(PaymentMapper mapper, ObjectMapper json) { this.mapper = mapper; this.json = json; }

  @Transactional
  public PaymentTransaction charge(PaymentCommands.OrderContext order, String username,
      String key, String requestHash) {
    PaymentTransaction payment = new PaymentTransaction();
    payment.setPaymentNo("P" + UUID.randomUUID().toString().replace("-", "").substring(0, 23).toUpperCase());
    payment.setOrderNo(order.orderNo());
    payment.setUsername(username);
    payment.setAttemptNo(mapper.latestAttempt(order.orderNo()) + 1);
    payment.setAmount(order.amount().setScale(2));
    payment.setIdempotencyKey(key);
    payment.setRequestHash(requestHash);
    payment.setStatus("PROCESSING");
    mapper.insert(payment);

    String buyer = "buyer:" + username;
    // 所有支付按固定账号顺序锁定，避免资金行的死锁。
    String first = buyer.compareTo(MERCHANT_ACCOUNT) < 0 ? buyer : MERCHANT_ACCOUNT;
    String second = buyer.compareTo(MERCHANT_ACCOUNT) < 0 ? MERCHANT_ACCOUNT : buyer;
    if (mapper.lockAccount(first) == null || mapper.lockAccount(second) == null) {
      throw new IllegalStateException("演示钱包账户不存在");
    }

    boolean paid = mapper.debitIfSufficient(buyer, payment.getAmount()) == 1;
    if (paid) {
      mapper.credit(MERCHANT_ACCOUNT, payment.getAmount());
      mapper.insertLedger(payment.getPaymentNo(), buyer, "DEBIT", payment.getAmount().negate());
      mapper.insertLedger(payment.getPaymentNo(), MERCHANT_ACCOUNT, "CREDIT", payment.getAmount());
      payment.setStatus("SUCCEEDED");
    } else {
      payment.setStatus("REJECTED");
    }
    mapper.updateById(payment);
    PaymentCommands.Event event = new PaymentCommands.Event("payment-result:" + payment.getPaymentNo(),
        order.orderNo(), payment.getPaymentNo(), paid, paid ? "钱包扣款成功" : "演示钱包余额不足，未扣款");
    try {
      mapper.insertOutbox(event.eventId(), paid ? "payment.succeeded.v1" : "payment.failed.v1",
          order.orderNo(), json.writeValueAsString(event));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("无法序列化支付事件", exception);
    }
    return payment;
  }
}
