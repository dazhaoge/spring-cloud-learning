package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("ai_conversation")
public class AiConversation {
  @TableId(type = IdType.INPUT) private String id;
  private String ownerUsername;
  private String title;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getOwnerUsername() { return ownerUsername; }
  public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
