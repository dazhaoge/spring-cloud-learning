package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 学习项目业务审计记录，不记录密码、令牌等认证凭据。 */
@TableName("operation_log")
public class OperationLog {
  @TableId private Long id;
  private String username;
  private String action;
  private String detail;
  private String result;
  private LocalDateTime createdAt;
  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getUsername() { return username; }
  public void setUsername(String username) { this.username = username; }
  public String getAction() { return action; }
  public void setAction(String action) { this.action = action; }
  public String getDetail() { return detail; }
  public void setDetail(String detail) { this.detail = detail; }
  public String getResult() { return result; }
  public void setResult(String result) { this.result = result; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
