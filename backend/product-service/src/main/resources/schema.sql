CREATE TABLE IF NOT EXISTS catalog_product (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  sku VARCHAR(64) NOT NULL UNIQUE,
  name VARCHAR(160) NOT NULL,
  description VARCHAR(1000) NOT NULL DEFAULT '',
  price DECIMAL(19, 2) NOT NULL,
  price_version BIGINT NOT NULL DEFAULT 1,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_catalog_product_price CHECK (price >= 0),
  KEY idx_catalog_product_status_id (status, id)
);
INSERT IGNORE INTO catalog_product (id, sku, name, description, price, status) VALUES
  (1001, 'LEARN-TSHIRT-001', 'Spring Cloud 学习纪念衫', '电商全流程示例商品，可加购、下单和秒杀。', 99.00, 'ACTIVE'),
  (1002, 'LEARN-MUG-001', '微服务架构马克杯', '学习商品服务、库存预留与订单快照。', 39.50, 'ACTIVE'),
  (1003, 'LEARN-BOOK-001', '分布式系统入门手册', '包含库存、消息可靠性和资金一致性练习。', 128.00, 'ACTIVE');
