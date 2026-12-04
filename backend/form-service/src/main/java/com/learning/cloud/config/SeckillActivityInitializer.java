package com.learning.cloud.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 初始化学习活动库存；setIfAbsent 保证多实例启动不会重置已售库存。 */
@Component
@Order(2)
public class SeckillActivityInitializer implements ApplicationRunner {
  private final StringRedisTemplate redis;
  private final JdbcTemplate jdbc;
  public SeckillActivityInitializer(StringRedisTemplate redis, JdbcTemplate jdbc) {
    this.redis = redis;
    this.jdbc = jdbc;
  }
  @Override
  public void run(ApplicationArguments args) {
    jdbc.execute("CREATE TABLE IF NOT EXISTS seckill_activity (id BIGINT PRIMARY KEY, " +
        "name VARCHAR(120) NOT NULL, stock INT NOT NULL, updated_at TIMESTAMP NOT NULL " +
        "DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP)");
    Integer succeeded = jdbc.queryForObject("SELECT COUNT(*) FROM seckill_order WHERE activity_id = 1001 " +
        "AND status = 'SUCCEEDED'", Integer.class);
    int initialStock = Math.max(100 - (succeeded == null ? 0 : succeeded), 0);
    jdbc.update("INSERT IGNORE INTO seckill_activity (id, name, stock) VALUES (1001, 'Redis 高并发学习秒杀', ?)", initialStock);
    Integer stock = jdbc.queryForObject("SELECT stock FROM seckill_activity WHERE id = 1001", Integer.class);
    // Redis 只保存可以售卖的缓存快照，不覆盖已经在运行中的预占状态。
    redis.opsForValue().setIfAbsent("seckill:activity:1001:stock", String.valueOf(stock));
  }
}
