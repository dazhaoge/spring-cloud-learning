package com.learning.cloud.client;

import java.math.BigDecimal;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "product-service")
public interface ProductClient {
  @GetMapping("/internal/products/{productId}")
  ProductQuote getActive(@PathVariable("productId") long productId,
      @RequestHeader("X-Internal-Token") String internalToken);

  record ProductQuote(long id, String sku, String name, String description,
      BigDecimal price, long priceVersion, String status) {}
}
