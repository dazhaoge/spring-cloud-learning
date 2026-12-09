CREATE TABLE IF NOT EXISTS commerce_order (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no VARCHAR(40) NOT NULL UNIQUE,
  username VARCHAR(80) NOT NULL,
  idempotency_key VARCHAR(100) NOT NULL,
  request_hash CHAR(64) NOT NULL,
  total_amount DECIMAL(19, 2) NOT NULL,
  status VARCHAR(32) NOT NULL,
  payment_deadline TIMESTAMP NULL,
  payment_request_key VARCHAR(100) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_user_idempotency (username, idempotency_key),
  UNIQUE KEY uk_order_user_payment_key (username, payment_request_key),
  KEY idx_order_user_created (username, created_at, id),
  KEY idx_order_status_deadline (status, payment_deadline)
);
CREATE TABLE IF NOT EXISTS commerce_order_item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no VARCHAR(40) NOT NULL,
  product_id BIGINT NOT NULL,
  sku_snapshot VARCHAR(64) NOT NULL,
  name_snapshot VARCHAR(160) NOT NULL,
  price_snapshot DECIMAL(19, 2) NOT NULL,
  price_version BIGINT NOT NULL,
  quantity INT NOT NULL,
  cart_line_token CHAR(36) NOT NULL,
  line_amount DECIMAL(19, 2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_item_product (order_no, product_id),
  KEY idx_order_item_order (order_no)
);
CREATE TABLE IF NOT EXISTS commerce_order_processed_event (
  event_id VARCHAR(80) PRIMARY KEY,
  processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS commerce_order_outbox (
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
  KEY idx_order_outbox_retry (status, next_attempt_at, id),
  KEY idx_order_outbox_lease (status, locked_until, id)
);
-- 同一用户同一时刻只允许一个未完成 checkout，防止延迟清购物车时重复生成多张订单。
CREATE TABLE IF NOT EXISTS commerce_active_checkout (
  username VARCHAR(80) PRIMARY KEY,
  order_no VARCHAR(40) NOT NULL UNIQUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_commerce_active_checkout_order (order_no)
);
CREATE TABLE IF NOT EXISTS commerce_order_state_history (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no VARCHAR(40) NOT NULL,
  from_status VARCHAR(32) NULL,
  to_status VARCHAR(32) NOT NULL,
  reason VARCHAR(160) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_order_history_order_time (order_no, created_at, id)
);
