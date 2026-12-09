package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;

@TableName("payment_transaction")
public class PaymentTransaction {
  @TableId(type = IdType.AUTO) private Long id;
  private String paymentNo;
  private String orderNo;
  private String username;
  private Integer attemptNo;
  private BigDecimal amount;
  private String idempotencyKey;
  private String requestHash;
  private String status;
  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getPaymentNo() { return paymentNo; }
  public void setPaymentNo(String paymentNo) { this.paymentNo = paymentNo; }
  public String getOrderNo() { return orderNo; }
  public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
  public String getUsername() { return username; }
  public void setUsername(String username) { this.username = username; }
  public Integer getAttemptNo() { return attemptNo; }
  public void setAttemptNo(Integer attemptNo) { this.attemptNo = attemptNo; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal amount) { this.amount = amount; }
  public String getIdempotencyKey() { return idempotencyKey; }
  public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
  public String getRequestHash() { return requestHash; }
  public void setRequestHash(String requestHash) { this.requestHash = requestHash; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
}
