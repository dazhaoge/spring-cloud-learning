package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("commerce_order")
public class CommerceOrder {
  @TableId(type = IdType.AUTO) private Long id;
  private String orderNo;
  private String username;
  private String idempotencyKey;
  private String requestHash;
  private BigDecimal totalAmount;
  private String status;
  private LocalDateTime paymentDeadline;
  private String paymentRequestKey;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getOrderNo() { return orderNo; }
  public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
  public String getUsername() { return username; }
  public void setUsername(String username) { this.username = username; }
  public String getIdempotencyKey() { return idempotencyKey; }
  public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
  public String getRequestHash() { return requestHash; }
  public void setRequestHash(String requestHash) { this.requestHash = requestHash; }
  public BigDecimal getTotalAmount() { return totalAmount; }
  public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public LocalDateTime getPaymentDeadline() { return paymentDeadline; }
  public void setPaymentDeadline(LocalDateTime paymentDeadline) { this.paymentDeadline = paymentDeadline; }
  public String getPaymentRequestKey() { return paymentRequestKey; }
  public void setPaymentRequestKey(String paymentRequestKey) { this.paymentRequestKey = paymentRequestKey; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
