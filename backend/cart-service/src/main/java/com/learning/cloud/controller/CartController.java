package com.learning.cloud.controller;

import com.learning.cloud.dto.AddCartItemRequest;
import com.learning.cloud.dto.ChangeCartItemRequest;
import com.learning.cloud.service.CartService;
import com.learning.cloud.vo.CartItemVo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/store/cart")
public class CartController {
  private final CartService cart;
  public CartController(CartService cart) { this.cart = cart; }

  @GetMapping
  public List<CartItemVo> list(Authentication authentication) { return cart.list(authentication.getName()); }

  @PostMapping("/items")
  public List<CartItemVo> add(Authentication authentication, @Valid @RequestBody AddCartItemRequest request) {
    cart.add(authentication.getName(), request);
    return cart.list(authentication.getName());
  }

  @PutMapping("/items/{productId}")
  public List<CartItemVo> quantity(Authentication authentication, @PathVariable long productId,
      @Valid @RequestBody ChangeCartItemRequest request) {
    cart.changeQuantity(authentication.getName(), productId, request.quantity());
    return cart.list(authentication.getName());
  }

  @DeleteMapping("/items/{productId}")
  public List<CartItemVo> remove(Authentication authentication, @PathVariable long productId) {
    cart.remove(authentication.getName(), productId);
    return cart.list(authentication.getName());
  }

  @DeleteMapping
  public void clear(Authentication authentication) { cart.clear(authentication.getName()); }

}
