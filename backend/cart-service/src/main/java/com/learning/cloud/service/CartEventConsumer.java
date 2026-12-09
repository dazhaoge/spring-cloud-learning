package com.learning.cloud.service;

import com.learning.cloud.config.CommerceCartRabbitConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
public class CartEventConsumer {
  private final CartService cart;
  public CartEventConsumer(CartService cart) { this.cart = cart; }
  @RabbitListener(queues = CommerceCartRabbitConfig.CART_CLEAR_QUEUE)
  public void clearAfterReserve(CartClearEvent event) {
    cart.clearAfterInventoryReserved(event.eventId(), event.username(), event.items());
  }
  public record CartLine(long productId, int quantity, String lineToken) {}
  public record CartClearEvent(String eventId, String username, List<CartLine> items) {}
}
