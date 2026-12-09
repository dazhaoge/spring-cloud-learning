package com.learning.cloud.client;

import com.learning.cloud.dto.OrderCommands;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "product-service")
public interface ProductClient {
  @GetMapping("/internal/products/{productId}")
  OrderCommands.ProductQuote quote(@PathVariable("productId") long productId,
      @RequestHeader("X-Internal-Token") String token);
}
