package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 秒杀成功后写入 MySQL 的订单记录；活动+用户唯一索引提供最终幂等保护。 */
@TableName("seckill_order")
public class SeckillOrder {
  @TableId private Long id;
  private Long activityId;
  private String username;
  private LocalDateTime createdAt;
  private String status;
  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public Long getActivityId() { return activityId; }
  public void setActivityId(Long activityId) { this.activityId = activityId; }
  public String getUsername() { return username; }
  public void setUsername(String username) { this.username = username; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
}
