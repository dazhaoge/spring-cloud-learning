package com.learning.cloud.service;

import com.learning.cloud.config.CommerceRabbitConfig;
import com.learning.cloud.dto.InventoryCommands;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class InventoryCommandConsumer {
  private final InventoryService inventory;
  private final InventoryProcessingGate processingGate;
  public InventoryCommandConsumer(InventoryService inventory, InventoryProcessingGate processingGate) {
    this.inventory = inventory;
    this.processingGate = processingGate;
  }

  @RabbitListener(queues = CommerceRabbitConfig.RESERVE_QUEUE, concurrency = "${app.inventory.consumer-concurrency:8}")
  public void reserve(InventoryCommands.Reserve command) {
    try (var lease = processingGate.acquire()) { inventory.reserve(command); }
  }

  @RabbitListener(queues = CommerceRabbitConfig.COMMIT_QUEUE)
  public void commit(InventoryCommands.OrderAction command) { inventory.commit(command); }

  @RabbitListener(queues = CommerceRabbitConfig.RELEASE_QUEUE)
  public void release(InventoryCommands.OrderAction command) { inventory.release(command); }
}
