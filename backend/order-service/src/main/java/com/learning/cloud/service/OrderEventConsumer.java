package com.learning.cloud.service;

import com.learning.cloud.config.CommerceRabbitConfig;
import com.learning.cloud.dto.OrderCommands;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventConsumer {
  private final OrderWorkflowService workflow;
  public OrderEventConsumer(OrderWorkflowService workflow) { this.workflow = workflow; }
  @RabbitListener(queues = CommerceRabbitConfig.INVENTORY_RESULT_QUEUE)
  public void inventoryResult(OrderCommands.InventoryResult event) { workflow.inventoryResult(event); }
  @RabbitListener(queues = CommerceRabbitConfig.PAYMENT_RESULT_QUEUE)
  public void paymentResult(OrderCommands.PaymentResult event) { workflow.paymentResult(event); }
}
