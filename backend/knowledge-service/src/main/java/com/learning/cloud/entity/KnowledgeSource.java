package com.learning.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("knowledge_source")
public class KnowledgeSource {
  @TableId(type = IdType.INPUT) private String id;
  private String datasetId;
  private String sourceType;
  private String externalId;
  private String title;
  private String canonicalUrl;
  private String contentHash;
  private String difyDocumentId;
  private LocalDateTime publishedAt;
  private LocalDateTime importedAt;
  private LocalDateTime expiresAt;
  private String status;
  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getDatasetId() { return datasetId; }
  public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
  public String getSourceType() { return sourceType; }
  public void setSourceType(String sourceType) { this.sourceType = sourceType; }
  public String getExternalId() { return externalId; }
  public void setExternalId(String externalId) { this.externalId = externalId; }
  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }
  public String getCanonicalUrl() { return canonicalUrl; }
  public void setCanonicalUrl(String canonicalUrl) { this.canonicalUrl = canonicalUrl; }
  public String getContentHash() { return contentHash; }
  public void setContentHash(String contentHash) { this.contentHash = contentHash; }
  public String getDifyDocumentId() { return difyDocumentId; }
  public void setDifyDocumentId(String difyDocumentId) { this.difyDocumentId = difyDocumentId; }
  public LocalDateTime getPublishedAt() { return publishedAt; }
  public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
  public LocalDateTime getImportedAt() { return importedAt; }
  public void setImportedAt(LocalDateTime importedAt) { this.importedAt = importedAt; }
  public LocalDateTime getExpiresAt() { return expiresAt; }
  public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
}
