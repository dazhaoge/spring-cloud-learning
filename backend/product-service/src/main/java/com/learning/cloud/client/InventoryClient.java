package com.learning.cloud.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** 商品管理通过库存服务初始化库存；商品服务不直接写库存表。 */
@FeignClient(name = "inventory-service")
public interface InventoryClient {
  @PostMapping("/internal/inventory")
  void initialize(@RequestBody InitializeInventoryRequest request,
      @RequestHeader("X-Internal-Token") String internalToken);

  @GetMapping("/internal/inventory/{productId}")
  boolean exists(@PathVariable("productId") long productId,
      @RequestHeader("X-Internal-Token") String internalToken);

  record InitializeInventoryRequest(long productId, int initialStock) {}
}
