CREATE TABLE IF NOT EXISTS inventory_stock (
  product_id BIGINT PRIMARY KEY,
  total_stock INT NOT NULL,
  available_stock INT NOT NULL,
  reserved_stock INT NOT NULL DEFAULT 0,
  sold_stock INT NOT NULL DEFAULT 0,
  version BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_inventory_stock_non_negative CHECK (total_stock >= 0 AND available_stock >= 0 AND reserved_stock >= 0 AND sold_stock >= 0),
  CONSTRAINT chk_inventory_stock_balance CHECK (total_stock = available_stock + reserved_stock + sold_stock)
);
CREATE TABLE IF NOT EXISTS inventory_reservation (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no VARCHAR(40) NOT NULL,
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL,
  status VARCHAR(16) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_inventory_reservation_quantity CHECK (quantity > 0),
  UNIQUE KEY uk_inventory_order_product (order_no, product_id),
  KEY idx_inventory_reservation_status_updated (status, updated_at)
);
CREATE TABLE IF NOT EXISTS inventory_processed_event (
  event_id VARCHAR(80) PRIMARY KEY,
  processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS inventory_outbox (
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
  KEY idx_inventory_outbox_retry (status, next_attempt_at, id),
  KEY idx_inventory_outbox_lease (status, locked_until, id)
);
INSERT IGNORE INTO inventory_stock (product_id, total_stock, available_stock, reserved_stock, sold_stock) VALUES
  (1001, 100, 100, 0, 0), (1002, 250, 250, 0, 0), (1003, 50, 50, 0, 0);
