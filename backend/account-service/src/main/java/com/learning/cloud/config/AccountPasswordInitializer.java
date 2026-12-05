package com.learning.cloud.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** 为学习用初始账号保存 BCrypt 哈希；不会覆盖已设置的账号密码。 */
@Component
@Order(0)
public class AccountPasswordInitializer implements ApplicationRunner {
  private final JdbcTemplate jdbc;
  private final PasswordEncoder passwordEncoder;

  public AccountPasswordInitializer(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
    this.jdbc = jdbc;
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public void run(ApplicationArguments args) {
    ensurePasswordHashColumn();
    String initialHash = passwordEncoder.encode("123456");
    jdbc.update("UPDATE demo_user SET password_hash = ? " +
        "WHERE password_hash IS NULL OR password_hash = ''", initialHash);
  }

  private void ensurePasswordHashColumn() {
    Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns " +
        "WHERE table_schema = DATABASE() AND table_name = 'demo_user' AND column_name = 'password_hash'",
        Integer.class);
    if (exists != null && exists == 0) {
      jdbc.execute("ALTER TABLE demo_user ADD COLUMN password_hash VARCHAR(100) DEFAULT NULL AFTER username");
    }
  }
}
