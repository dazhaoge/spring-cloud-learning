-- 代码练习记录归 form-service 所有；每个用户只能读取和修改自己的记录。
CREATE TABLE IF NOT EXISTS code_snippet (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  owner_username VARCHAR(80) NOT NULL,
  title VARCHAR(120) NOT NULL,
  description VARCHAR(2000) NOT NULL DEFAULT '',
  language VARCHAR(16) NOT NULL,
  source_code MEDIUMTEXT NOT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_code_snippet_owner_updated (owner_username, deleted, updated_at, id)
);
