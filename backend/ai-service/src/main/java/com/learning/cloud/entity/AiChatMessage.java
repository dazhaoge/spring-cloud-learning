package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("ai_chat_message")
public class AiChatMessage {
  @TableId(type = IdType.INPUT) private String id;
  private String conversationId;
  private String branchId;
  private String parentMessageId;
  private String role;
  private String content;
  private String sourcesJson;
  private String status;
  private LocalDateTime createdAt;
  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getConversationId() { return conversationId; }
  public void setConversationId(String conversationId) { this.conversationId = conversationId; }
  public String getBranchId() { return branchId; }
  public void setBranchId(String branchId) { this.branchId = branchId; }
  public String getParentMessageId() { return parentMessageId; }
  public void setParentMessageId(String parentMessageId) { this.parentMessageId = parentMessageId; }
  public String getRole() { return role; }
  public void setRole(String role) { this.role = role; }
  public String getContent() { return content; }
  public void setContent(String content) { this.content = content; }
  public String getSourcesJson() { return sourcesJson; }
  public void setSourcesJson(String sourcesJson) { this.sourcesJson = sourcesJson; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
