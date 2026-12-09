package com.learning.cloud.service;

import com.learning.cloud.client.OrderClient;
import com.learning.cloud.dto.PaymentCommands;
import com.learning.cloud.entity.PaymentTransaction;
import com.learning.cloud.mapper.PaymentMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentService {
  private final PaymentMapper mapper;
  private final OrderClient orders;
  private final PaymentWriteService writer;
  private final String internalToken;
  public PaymentService(PaymentMapper mapper, OrderClient orders, PaymentWriteService writer,
      @Value("${app.internal-token:local-internal-token}") String internalToken) {
    this.mapper = mapper;
    this.orders = orders;
    this.writer = writer;
    this.internalToken = internalToken;
  }

  public PaymentCommands.PaymentVo pay(String username, String orderNo, String key) {
    if (key == null || key.isBlank() || key.length() > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key 必须为 1 到 100 个字符");
    }
    PaymentTransaction previous = mapper.findByKey(username, key);
    if (previous != null) {
      String previousHash = requestHash(orderNo, previous.getAmount().toPlainString());
      return toVo(resolveKey(previous, previousHash), true);
    }

    PaymentCommands.OrderContext context = orders.paymentContext(orderNo, internalToken);
    if (!username.equals(context.username())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
    boolean pending = "PENDING_PAYMENT".equals(context.status());
    boolean sameRequestProcessing = "PAYMENT_PROCESSING".equals(context.status())
        && key.equals(context.paymentRequestKey());
    if (!pending && !sameRequestProcessing) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "订单已过期或当前状态不能支付");
    }
    if (pending && (context.deadline() == null || !context.deadline().isAfter(java.time.LocalDateTime.now()))) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "订单已过期或当前状态不能支付");
    }
    PaymentCommands.BeginPaymentResult started = orders.beginPayment(orderNo, username, key, internalToken);
    if (!started.accepted()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, started.reason());
    }
    return new PaymentCommands.PaymentVo(null, orderNo, context.amount(), "PROCESSING",
        "支付请求已与订单状态同事务写入 Outbox，后台将可靠处理，请刷新订单查看结果", false);
  }

  /** MQ 重复投递时先检查支付幂等记录，再校验订单状态。成功事件可能已让订单进入 PAID。 */
  public void process(PaymentCommands.PaymentRequest request) {
    if (mapper.findByKey(request.username(), request.idempotencyKey()) != null) return;
    mapper.ensureBuyerAccount(request.username());
    PaymentCommands.OrderContext context = orders.paymentContext(request.orderNo(), internalToken);
    if (!request.username().equals(context.username()) || !"PAYMENT_PROCESSING".equals(context.status())
        || !request.idempotencyKey().equals(context.paymentRequestKey())) {
      throw new IllegalStateException("支付命令与订单当前支付尝试不匹配，需保留消息并人工核对");
    }
    writer.charge(context, request.username(), request.idempotencyKey(),
        requestHash(request.orderNo(), context.amount().toPlainString()));
  }

  public PaymentCommands.WalletVo wallet(String username) {
    mapper.ensureBuyerAccount(username);
    var account = mapper.findAccount("buyer:" + username);
    if (account == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "没有演示钱包账户");
    return new PaymentCommands.WalletVo(account.accountNo(), account.ownerName(), account.balance(), account.version());
  }

  public java.util.List<PaymentCommands.LedgerVo> ledger(String username) {
    return mapper.recentLedger(username);
  }

  private PaymentTransaction resolveKey(PaymentTransaction payment, String requestHash) {
    if (!MessageDigest.isEqual(payment.getRequestHash().getBytes(StandardCharsets.US_ASCII),
        requestHash.getBytes(StandardCharsets.US_ASCII))) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency-Key 已用于其他订单或金额");
    }
    return payment;
  }

  private String requestHash(String orderNo, String amount) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest((orderNo + ":" + amount).getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException("无法生成支付幂等摘要", exception);
    }
  }

  private PaymentCommands.PaymentVo toVo(PaymentTransaction payment, boolean duplicate) {
    String message = "SUCCEEDED".equals(payment.getStatus()) ? "支付成功，等待订单服务确认"
        : "REJECTED".equals(payment.getStatus()) ? "演示钱包余额不足，未扣款" : "支付处理中";
    return new PaymentCommands.PaymentVo(payment.getPaymentNo(), payment.getOrderNo(),
        payment.getAmount(), payment.getStatus(), message, duplicate);
  }
}
