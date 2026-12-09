package com.learning.cloud.service;

import com.learning.cloud.mapper.CommerceOrderMapper;
import java.time.LocalDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Scans only expired PENDING_PAYMENT orders; payment and timeout compete by database CAS. */
@Component
public class OrderExpirationScheduler {
  private final CommerceOrderMapper orders;
  private final OrderWorkflowService workflow;

  public OrderExpirationScheduler(CommerceOrderMapper orders, OrderWorkflowService workflow) {
    this.orders = orders;
    this.workflow = workflow;
  }

  @Scheduled(fixedDelayString = "${app.order.expiration-scan-delay-ms:5000}")
  public void cancelExpiredOrders() {
    for (String orderNo : orders.expiredOrderNos(LocalDateTime.now())) {
      workflow.expireIfDue(orderNo);
    }
  }
}
