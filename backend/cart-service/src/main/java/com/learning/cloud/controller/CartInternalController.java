package com.learning.cloud.controller;

import com.learning.cloud.service.CartService;
import com.learning.cloud.vo.CartItemVo;
import com.learning.cloud.web.InternalApiToken;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/cart")
public class CartInternalController {
  private final CartService cart;
  private final InternalApiToken internalToken;
  public CartInternalController(CartService cart, InternalApiToken internalToken) {
    this.cart = cart;
    this.internalToken = internalToken;
  }

  @GetMapping("/{username}")
  public List<CartItemVo> getForCheckout(@PathVariable String username,
      @RequestHeader("X-Internal-Token") String suppliedToken) {
    internalToken.require(suppliedToken);
    return cart.list(username);
  }
}
