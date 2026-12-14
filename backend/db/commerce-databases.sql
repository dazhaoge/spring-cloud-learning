-- 一次性创建电商示例各服务的逻辑数据库；已有 MySQL 数据卷请在 HexHub 中手动执行本文件。
-- 示例开发账号沿用 learning；生产环境应为各服务创建独立、最小权限的数据库用户。
CREATE DATABASE IF NOT EXISTS learning_product CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS learning_inventory CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS learning_cart CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS learning_order CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS learning_payment CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS learning_notifications CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'learning'@'%' IDENTIFIED BY 'learning_pass';
GRANT ALL PRIVILEGES ON learning_product.* TO 'learning'@'%';
GRANT ALL PRIVILEGES ON learning_inventory.* TO 'learning'@'%';
GRANT ALL PRIVILEGES ON learning_cart.* TO 'learning'@'%';
GRANT ALL PRIVILEGES ON learning_order.* TO 'learning'@'%';
GRANT ALL PRIVILEGES ON learning_payment.* TO 'learning'@'%';
GRANT ALL PRIVILEGES ON learning_notifications.* TO 'learning'@'%';
FLUSH PRIVILEGES;
