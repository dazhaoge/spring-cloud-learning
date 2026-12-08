-- Dify remains the vector store; these tables track source ownership, deduplication and async ingestion.
CREATE TABLE IF NOT EXISTS knowledge_ingestion_job (
  id CHAR(36) PRIMARY KEY,
  owner_username VARCHAR(80) NOT NULL,
  dataset_id CHAR(36) NOT NULL,
  source_id CHAR(36) NOT NULL,
  source_type VARCHAR(24) NOT NULL,
  source_name VARCHAR(255) NOT NULL,
  source_url VARCHAR(2048) NULL,
  storage_path VARCHAR(1024) NULL,
  content_text MEDIUMTEXT NULL,
  status VARCHAR(24) NOT NULL,
  dify_document_id VARCHAR(100) NULL,
  dify_batch_id VARCHAR(100) NULL,
  error_message VARCHAR(2000) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  KEY idx_knowledge_job_owner_created (owner_username, created_at),
  KEY idx_knowledge_job_status_updated (status, updated_at)
);

CREATE TABLE IF NOT EXISTS knowledge_source (
  id CHAR(36) PRIMARY KEY,
  dataset_id CHAR(36) NOT NULL,
  source_type VARCHAR(24) NOT NULL,
  external_id VARCHAR(500) NOT NULL,
  title VARCHAR(255) NOT NULL,
  canonical_url VARCHAR(2048) NULL,
  content_hash CHAR(64) NOT NULL,
  dify_document_id VARCHAR(100) NULL,
  published_at DATETIME NULL,
  imported_at DATETIME NOT NULL,
  expires_at DATETIME NULL,
  status VARCHAR(24) NOT NULL,
  UNIQUE KEY uk_knowledge_source_external (dataset_id, source_type, external_id(191)),
  UNIQUE KEY uk_knowledge_source_hash (dataset_id, source_type, content_hash),
  KEY idx_knowledge_source_expiry (source_type, expires_at),
  KEY idx_knowledge_source_dataset_imported (dataset_id, imported_at)
);

CREATE TABLE IF NOT EXISTS knowledge_weibo_sync_job (
  id CHAR(36) PRIMARY KEY,
  owner_username VARCHAR(80) NOT NULL,
  dataset_id CHAR(36) NOT NULL,
  sync_key VARCHAR(120) NOT NULL,
  since_at DATETIME NOT NULL,
  until_at DATETIME NOT NULL,
  current_page INT NOT NULL DEFAULT 0,
  current_cursor VARCHAR(1000) NULL,
  accepted_count INT NOT NULL DEFAULT 0,
  duplicate_count INT NOT NULL DEFAULT 0,
  status VARCHAR(24) NOT NULL,
  error_message VARCHAR(2000) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  UNIQUE KEY uk_weibo_sync_key (sync_key),
  KEY idx_weibo_sync_owner_created (owner_username, created_at),
  KEY idx_weibo_sync_status_updated (status, updated_at)
);
