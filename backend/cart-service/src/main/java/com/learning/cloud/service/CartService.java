package com.learning.cloud.service;

import com.learning.cloud.client.ProductClient;
import com.learning.cloud.dto.AddCartItemRequest;
import com.learning.cloud.entity.CartItem;
import com.learning.cloud.mapper.CartItemMapper;
import com.learning.cloud.vo.CartItemVo;
import com.learning.cloud.web.InternalApiToken;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CartService {
  private final CartItemMapper items;
  private final ProductClient products;
  private final InternalApiToken internalToken;
  private final String tokenValue;

  public CartService(CartItemMapper items, ProductClient products, InternalApiToken internalToken,
      @Value("${app.internal-token:local-internal-token}") String tokenValue) {
    this.items = items;
    this.products = products;
    this.internalToken = internalToken;
    this.tokenValue = tokenValue;
  }

  public List<CartItemVo> list(String username) {
    return items.findByUsername(username).stream()
        .map(item -> new CartItemVo(item.getProductId(), item.getQuantity(), item.getLineToken())).toList();
  }

  public List<CartItemVo> getForCheckout(String username, String suppliedToken) {
    internalToken.require(suppliedToken);
    return list(username);
  }

  public void add(String username, AddCartItemRequest request) {
    // 只允许已上架商品进入购物车；价格不会存入购物车，结算会再次读取商品服务。
    products.getActive(request.productId(), tokenValue);
    items.addQuantity(username, request.productId(), request.quantity());
  }

  public void changeQuantity(String username, long productId, int quantity) {
    if (quantity == 0) { items.remove(username, productId); return; }
    if (items.updateQuantity(username, productId, quantity) == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "购物车中没有该商品");
    }
  }

  public void remove(String username, long productId) { items.remove(username, productId); }
  public void clear(String username) { items.clear(username); }

  @Transactional
  public void clearAfterInventoryReserved(String eventId, String username,
      List<CartEventConsumer.CartLine> orderedLines) {
    if (items.markEventProcessed(eventId) == 0) return;
    // Delete only unchanged rows from the checkout snapshot; later edits/additions survive.
    for (CartEventConsumer.CartLine line : orderedLines) {
      items.removeIfUnchanged(username, line.productId(), line.lineToken());
    }
  }
}
