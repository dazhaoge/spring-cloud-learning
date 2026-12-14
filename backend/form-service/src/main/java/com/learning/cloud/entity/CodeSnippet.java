package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/** 当前用户保存的一份练习代码；源码仅作为文本保存，不会在服务端执行。 */
@TableName("code_snippet")
public class CodeSnippet {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String ownerUsername;
  private String title;
  private String description;
  private String language;
  private String sourceCode;
  @TableLogic(value = "0", delval = "1")
  private Integer deleted;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getOwnerUsername() { return ownerUsername; }
  public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }
  public String getDescription() { return description; }
  public void setDescription(String description) { this.description = description; }
  public String getLanguage() { return language; }
  public void setLanguage(String language) { this.language = language; }
  public String getSourceCode() { return sourceCode; }
  public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
  public Integer getDeleted() { return deleted; }
  public void setDeleted(Integer deleted) { this.deleted = deleted; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
