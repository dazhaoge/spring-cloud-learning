package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** Cart row stores product identity and quantity only; checkout rereads the catalog price. */
@TableName("cart_item")
public class CartItem {
  @TableId(type = IdType.AUTO) private Long id;
  private String username;
  private Long productId;
  private Integer quantity;
  private String lineToken;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getUsername() { return username; }
  public void setUsername(String username) { this.username = username; }
  public Long getProductId() { return productId; }
  public void setProductId(Long productId) { this.productId = productId; }
  public Integer getQuantity() { return quantity; }
  public void setQuantity(Integer quantity) { this.quantity = quantity; }
  public String getLineToken() { return lineToken; }
  public void setLineToken(String lineToken) { this.lineToken = lineToken; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
