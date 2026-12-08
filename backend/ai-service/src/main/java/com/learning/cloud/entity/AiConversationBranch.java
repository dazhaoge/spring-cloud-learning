package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("ai_conversation_branch")
public class AiConversationBranch {
  @TableId(type = IdType.INPUT) private String id;
  private String conversationId;
  private String name;
  private String forkedFromMessageId;
  private String difyConversationId;
  private LocalDateTime createdAt;
  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getConversationId() { return conversationId; }
  public void setConversationId(String conversationId) { this.conversationId = conversationId; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getForkedFromMessageId() { return forkedFromMessageId; }
  public void setForkedFromMessageId(String forkedFromMessageId) { this.forkedFromMessageId = forkedFromMessageId; }
  public String getDifyConversationId() { return difyConversationId; }
  public void setDifyConversationId(String difyConversationId) { this.difyConversationId = difyConversationId; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
