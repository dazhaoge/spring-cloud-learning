package com.learning.cloud.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 给已存在的学习数据库补上订单状态列；首次安装也能兼容 schema.sql 创建的旧表。 */
@Component
@Order(1)
public class SeckillOrderSchemaInitializer implements ApplicationRunner {
  private final JdbcTemplate jdbc;
  public SeckillOrderSchemaInitializer(JdbcTemplate jdbc) { this.jdbc = jdbc; }

  @Override public void run(ApplicationArguments args) {
    Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns " +
        "WHERE table_schema = DATABASE() AND table_name = 'seckill_order' AND column_name = 'status'", Integer.class);
    if (exists != null && exists == 0) {
      jdbc.execute("ALTER TABLE seckill_order ADD COLUMN status VARCHAR(24) NOT NULL DEFAULT 'SUCCEEDED'");
    }
    jdbc.execute("CREATE TABLE IF NOT EXISTS operation_log (id BIGINT PRIMARY KEY AUTO_INCREMENT, " +
        "username VARCHAR(80) NOT NULL, action VARCHAR(80) NOT NULL, detail VARCHAR(500) NOT NULL, " +
        "result VARCHAR(24) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
        "KEY idx_operation_log_created_at (created_at), KEY idx_operation_log_username (username))");
  }
}
