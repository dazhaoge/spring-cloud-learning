package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("knowledge_ingestion_job")
public class KnowledgeIngestionJob {
  @TableId(type = IdType.INPUT) private String id;
  private String ownerUsername;
  private String datasetId;
  private String sourceId;
  private String sourceType;
  private String sourceName;
  private String sourceUrl;
  private String storagePath;
  private String contentText;
  private String status;
  private String difyDocumentId;
  private String difyBatchId;
  private String errorMessage;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getOwnerUsername() { return ownerUsername; }
  public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
  public String getDatasetId() { return datasetId; }
  public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
  public String getSourceId() { return sourceId; }
  public void setSourceId(String sourceId) { this.sourceId = sourceId; }
  public String getSourceType() { return sourceType; }
  public void setSourceType(String sourceType) { this.sourceType = sourceType; }
  public String getSourceName() { return sourceName; }
  public void setSourceName(String sourceName) { this.sourceName = sourceName; }
  public String getSourceUrl() { return sourceUrl; }
  public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
  public String getStoragePath() { return storagePath; }
  public void setStoragePath(String storagePath) { this.storagePath = storagePath; }
  public String getContentText() { return contentText; }
  public void setContentText(String contentText) { this.contentText = contentText; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public String getDifyDocumentId() { return difyDocumentId; }
  public void setDifyDocumentId(String difyDocumentId) { this.difyDocumentId = difyDocumentId; }
  public String getDifyBatchId() { return difyBatchId; }
  public void setDifyBatchId(String difyBatchId) { this.difyBatchId = difyBatchId; }
  public String getErrorMessage() { return errorMessage; }
  public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
