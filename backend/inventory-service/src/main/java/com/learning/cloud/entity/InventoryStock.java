package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.IdType;

@TableName("inventory_stock")
public class InventoryStock {
  @TableId(value = "product_id", type = IdType.INPUT)
  private Long productId;
  private Integer totalStock;
  private Integer availableStock;
  private Integer reservedStock;
  private Integer soldStock;
  private Long version;
  public Long getProductId() { return productId; }
  public void setProductId(Long productId) { this.productId = productId; }
  public Integer getTotalStock() { return totalStock; }
  public void setTotalStock(Integer totalStock) { this.totalStock = totalStock; }
  public Integer getAvailableStock() { return availableStock; }
  public void setAvailableStock(Integer availableStock) { this.availableStock = availableStock; }
  public Integer getReservedStock() { return reservedStock; }
  public void setReservedStock(Integer reservedStock) { this.reservedStock = reservedStock; }
  public Integer getSoldStock() { return soldStock; }
  public void setSoldStock(Integer soldStock) { this.soldStock = soldStock; }
  public Long getVersion() { return version; }
  public void setVersion(Long version) { this.version = version; }
}
