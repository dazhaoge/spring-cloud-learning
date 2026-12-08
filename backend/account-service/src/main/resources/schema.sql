CREATE TABLE IF NOT EXISTS tutorial_note (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(120) NOT NULL,
  content TEXT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS demo_form (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL,
  description TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  KEY idx_demo_form_deleted_id (deleted, id),
  KEY idx_demo_form_deleted_created_id (deleted, created_at, id)
);

-- 钱包交易教程：余额、两条分录和 Outbox 必须在同一个 MySQL 事务中提交。
CREATE TABLE IF NOT EXISTS wallet_account (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  account_no VARCHAR(40) NOT NULL UNIQUE,
  display_name VARCHAR(100) NOT NULL,
  balance DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
  version BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_wallet_balance_non_negative CHECK (balance >= 0)
);
INSERT IGNORE INTO wallet_account (account_no, display_name, balance) VALUES
  ('DEMO-1001', '演示账户 A', 1000.00),
  ('DEMO-1002', '演示账户 B', 500.00);

CREATE TABLE IF NOT EXISTS wallet_transfer (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  idempotency_key VARCHAR(100) NOT NULL UNIQUE,
  request_hash CHAR(64) NOT NULL,
  from_account VARCHAR(40) NOT NULL,
  to_account VARCHAR(40) NOT NULL,
  amount DECIMAL(19, 2) NOT NULL,
  status VARCHAR(20) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_wallet_transfer_created (created_at, id)
);
CREATE TABLE IF NOT EXISTS wallet_ledger (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  transfer_id BIGINT NOT NULL,
  account_no VARCHAR(40) NOT NULL,
  entry_type VARCHAR(10) NOT NULL,
  amount DECIMAL(19, 2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_wallet_ledger_transfer_account (transfer_id, account_no),
  KEY idx_wallet_ledger_account_created (account_no, created_at, id)
);
CREATE TABLE IF NOT EXISTS wallet_outbox (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  event_id CHAR(36) NOT NULL UNIQUE,
  transfer_id BIGINT NOT NULL UNIQUE,
  payload JSON NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  attempts INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_wallet_outbox_status_created (status, created_at, id)
);
CREATE TABLE IF NOT EXISTS wallet_balance_projection (
  account_no VARCHAR(40) PRIMARY KEY,
  balance DECIMAL(19, 2) NOT NULL,
  version BIGINT NOT NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS wallet_processed_event (
  event_id CHAR(36) PRIMARY KEY,
  processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS demo_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(80) NOT NULL UNIQUE,
  password_hash VARCHAR(100) DEFAULT NULL,
  display_name VARCHAR(120) NOT NULL,
  email VARCHAR(180) NOT NULL DEFAULT '',
  avatar VARCHAR(500) NOT NULL DEFAULT '',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT IGNORE INTO demo_user (id, username, display_name, email) VALUES
  (1, 'admin', '学习管理员', 'admin@example.test'),
  (2, 'vben', 'Super User', 'vben@example.test'),
  (3, 'jack', 'Regular User', 'jack@example.test');
CREATE TABLE IF NOT EXISTS sys_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL
);
CREATE TABLE IF NOT EXISTS sys_permission (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(120) NOT NULL UNIQUE,
  name VARCHAR(160) NOT NULL,
  resource VARCHAR(160) NOT NULL
);
CREATE TABLE IF NOT EXISTS sys_user_role (
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  PRIMARY KEY (user_id, role_id),
  FOREIGN KEY (user_id) REFERENCES demo_user(id),
  FOREIGN KEY (role_id) REFERENCES sys_role(id)
);
CREATE TABLE IF NOT EXISTS sys_role_permission (
  role_id BIGINT NOT NULL,
  permission_id BIGINT NOT NULL,
  PRIMARY KEY (role_id, permission_id),
  FOREIGN KEY (role_id) REFERENCES sys_role(id),
  FOREIGN KEY (permission_id) REFERENCES sys_permission(id)
);
INSERT INTO tutorial_note (title, content) SELECT '欢迎', 'HexHub 已可连接此学习数据库。' WHERE NOT EXISTS (SELECT 1 FROM tutorial_note);
CREATE TABLE IF NOT EXISTS seckill_order (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  activity_id BIGINT NOT NULL,
  username VARCHAR(80) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  status VARCHAR(24) NOT NULL DEFAULT 'SUCCEEDED',
  UNIQUE KEY uk_seckill_activity_user (activity_id, username),
  KEY idx_seckill_activity (activity_id)
);
CREATE TABLE IF NOT EXISTS operation_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(80) NOT NULL,
  action VARCHAR(80) NOT NULL,
  detail VARCHAR(500) NOT NULL,
  result VARCHAR(24) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_operation_log_created_at (created_at),
  KEY idx_operation_log_username (username)
);
CREATE TABLE IF NOT EXISTS seckill_activity (
  id BIGINT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  stock INT NOT NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
INSERT IGNORE INTO seckill_activity (id, name, stock) VALUES (1001, 'Redis 高并发学习秒杀', 100);
