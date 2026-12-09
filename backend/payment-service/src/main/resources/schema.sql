CREATE TABLE IF NOT EXISTS payment_wallet_account (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  account_no VARCHAR(80) NOT NULL UNIQUE,
  owner_name VARCHAR(80) NOT NULL,
  balance DECIMAL(19, 2) NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_payment_wallet_balance CHECK (balance >= 0)
);
INSERT IGNORE INTO payment_wallet_account (account_no, owner_name, balance) VALUES
  ('buyer:vben', 'vben 演示买家', 10000.00),
  ('buyer:jack', 'jack 演示买家', 10000.00),
  ('buyer:admin', 'admin 演示买家', 10000.00),
  ('merchant:learning', '学习商城商户', 0.00);
CREATE TABLE IF NOT EXISTS payment_transaction (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  payment_no VARCHAR(40) NOT NULL UNIQUE,
  order_no VARCHAR(40) NOT NULL,
  attempt_no INT NOT NULL,
  username VARCHAR(80) NOT NULL,
  amount DECIMAL(19, 2) NOT NULL,
  idempotency_key VARCHAR(100) NOT NULL,
  request_hash CHAR(64) NOT NULL,
  status VARCHAR(24) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_payment_user_idempotency (username, idempotency_key),
  UNIQUE KEY uk_payment_order_attempt (order_no, attempt_no),
  KEY idx_payment_user_created (username, created_at, id)
);
CREATE TABLE IF NOT EXISTS payment_ledger_entry (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  payment_no VARCHAR(40) NOT NULL,
  account_no VARCHAR(80) NOT NULL,
  entry_type VARCHAR(12) NOT NULL,
  amount DECIMAL(19, 2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_payment_ledger_account (payment_no, account_no),
  KEY idx_payment_ledger_account_created (account_no, created_at, id)
);
CREATE TABLE IF NOT EXISTS payment_outbox (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  event_id VARCHAR(80) NOT NULL UNIQUE,
  event_type VARCHAR(80) NOT NULL,
  aggregate_id VARCHAR(80) NOT NULL,
  payload JSON NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  attempts INT NOT NULL DEFAULT 0,
  next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  locked_until TIMESTAMP NULL,
  last_error VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_payment_outbox_retry (status, next_attempt_at, id),
  KEY idx_payment_outbox_lease (status, locked_until, id)
);
