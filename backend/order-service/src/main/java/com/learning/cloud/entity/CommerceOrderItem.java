package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;

@TableName("commerce_order_item")
public class CommerceOrderItem {
  @TableId(type = IdType.AUTO) private Long id;
  private String orderNo;
  private Long productId;
  private String skuSnapshot;
  private String nameSnapshot;
  private BigDecimal priceSnapshot;
  private Long priceVersion;
  private Integer quantity;
  private String cartLineToken;
  private BigDecimal lineAmount;
  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getOrderNo() { return orderNo; }
  public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
  public Long getProductId() { return productId; }
  public void setProductId(Long productId) { this.productId = productId; }
  public String getSkuSnapshot() { return skuSnapshot; }
  public void setSkuSnapshot(String skuSnapshot) { this.skuSnapshot = skuSnapshot; }
  public String getNameSnapshot() { return nameSnapshot; }
  public void setNameSnapshot(String nameSnapshot) { this.nameSnapshot = nameSnapshot; }
  public BigDecimal getPriceSnapshot() { return priceSnapshot; }
  public void setPriceSnapshot(BigDecimal priceSnapshot) { this.priceSnapshot = priceSnapshot; }
  public Long getPriceVersion() { return priceVersion; }
  public void setPriceVersion(Long priceVersion) { this.priceVersion = priceVersion; }
  public Integer getQuantity() { return quantity; }
  public void setQuantity(Integer quantity) { this.quantity = quantity; }
  public String getCartLineToken() { return cartLineToken; }
  public void setCartLineToken(String cartLineToken) { this.cartLineToken = cartLineToken; }
  public BigDecimal getLineAmount() { return lineAmount; }
  public void setLineAmount(BigDecimal lineAmount) { this.lineAmount = lineAmount; }
}
