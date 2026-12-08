-- MySQL 8.0: runs once for new Compose volumes; for existing databases execute this file in HexHub.
CREATE TABLE IF NOT EXISTS ai_conversation (
  id CHAR(36) PRIMARY KEY,
  owner_username VARCHAR(80) NOT NULL,
  title VARCHAR(160) NOT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  KEY idx_ai_conversation_owner_updated (owner_username, updated_at)
);

CREATE TABLE IF NOT EXISTS ai_conversation_branch (
  id CHAR(36) PRIMARY KEY,
  conversation_id CHAR(36) NOT NULL,
  name VARCHAR(120) NOT NULL,
  forked_from_message_id CHAR(36) NULL,
  dify_conversation_id VARCHAR(100) NULL,
  created_at DATETIME NOT NULL,
  KEY idx_ai_branch_conversation_created (conversation_id, created_at),
  CONSTRAINT fk_ai_branch_conversation FOREIGN KEY (conversation_id) REFERENCES ai_conversation(id)
);

CREATE TABLE IF NOT EXISTS ai_chat_message (
  id CHAR(36) PRIMARY KEY,
  conversation_id CHAR(36) NOT NULL,
  branch_id CHAR(36) NOT NULL,
  parent_message_id CHAR(36) NULL,
  role VARCHAR(16) NOT NULL,
  content MEDIUMTEXT NOT NULL,
  sources_json JSON NULL,
  status VARCHAR(16) NOT NULL,
  created_at DATETIME NOT NULL,
  KEY idx_ai_message_branch_created (branch_id, created_at),
  KEY idx_ai_message_conversation (conversation_id),
  CONSTRAINT fk_ai_message_conversation FOREIGN KEY (conversation_id) REFERENCES ai_conversation(id),
  CONSTRAINT fk_ai_message_branch FOREIGN KEY (branch_id) REFERENCES ai_conversation_branch(id)
);
