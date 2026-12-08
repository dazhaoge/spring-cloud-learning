package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("knowledge_weibo_sync_job")
public class WeiboSyncJob {
  @TableId(type = IdType.INPUT) private String id;
  private String ownerUsername;
  private String datasetId;
  private String syncKey;
  private LocalDateTime sinceAt;
  private LocalDateTime untilAt;
  private int currentPage;
  private String currentCursor;
  private int acceptedCount;
  private int duplicateCount;
  private String status;
  private String errorMessage;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getOwnerUsername() { return ownerUsername; }
  public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
  public String getDatasetId() { return datasetId; }
  public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
  public String getSyncKey() { return syncKey; }
  public void setSyncKey(String syncKey) { this.syncKey = syncKey; }
  public LocalDateTime getSinceAt() { return sinceAt; }
  public void setSinceAt(LocalDateTime sinceAt) { this.sinceAt = sinceAt; }
  public LocalDateTime getUntilAt() { return untilAt; }
  public void setUntilAt(LocalDateTime untilAt) { this.untilAt = untilAt; }
  public int getCurrentPage() { return currentPage; }
  public void setCurrentPage(int currentPage) { this.currentPage = currentPage; }
  public String getCurrentCursor() { return currentCursor; }
  public void setCurrentCursor(String currentCursor) { this.currentCursor = currentCursor; }
  public int getAcceptedCount() { return acceptedCount; }
  public void setAcceptedCount(int acceptedCount) { this.acceptedCount = acceptedCount; }
  public int getDuplicateCount() { return duplicateCount; }
  public void setDuplicateCount(int duplicateCount) { this.duplicateCount = duplicateCount; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public String getErrorMessage() { return errorMessage; }
  public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
