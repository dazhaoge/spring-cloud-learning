CREATE TABLE IF NOT EXISTS cart_item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(80) NOT NULL,
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL,
  line_token CHAR(36) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_cart_item_quantity CHECK (quantity > 0),
  UNIQUE KEY uk_cart_user_product (username, product_id),
  KEY idx_cart_user_updated (username, updated_at)
);
CREATE TABLE IF NOT EXISTS cart_processed_event (
  event_id VARCHAR(80) PRIMARY KEY,
  processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
