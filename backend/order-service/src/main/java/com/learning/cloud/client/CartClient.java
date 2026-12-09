package com.learning.cloud.client;

import com.learning.cloud.dto.OrderCommands;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "cart-service")
public interface CartClient {
  @GetMapping("/internal/cart/{username}")
  List<OrderCommands.CartLine> findForCheckout(@PathVariable("username") String username,
      @RequestHeader("X-Internal-Token") String token);
}
