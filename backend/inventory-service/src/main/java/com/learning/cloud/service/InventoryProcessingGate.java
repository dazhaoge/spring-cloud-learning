package com.learning.cloud.service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Redis Lua semaphore caps concurrent inventory transactions across all service instances.
 * RabbitMQ remains the durable backlog and MySQL remains the authoritative stock ledger.
 */
@Component
public class InventoryProcessingGate {
  private static final Logger log = LoggerFactory.getLogger(InventoryProcessingGate.class);
  private static final String LEASE_KEY = "commerce:inventory:in-flight";
  private static final DefaultRedisScript<Long> ACQUIRE = new DefaultRedisScript<>(
      "redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', ARGV[1]); "
          + "if redis.call('ZSCORE', KEYS[1], ARGV[2]) then return 1 end; "
          + "if redis.call('ZCARD', KEYS[1]) >= tonumber(ARGV[3]) then return 0 end; "
          + "redis.call('ZADD', KEYS[1], ARGV[4], ARGV[2]); return 1", Long.class);
  private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>(
      "return redis.call('ZREM', KEYS[1], ARGV[1])", Long.class);
  private final StringRedisTemplate redis;
  private final int maxInFlight;
  private final long leaseSeconds;
  private final long waitSeconds;

  public InventoryProcessingGate(StringRedisTemplate redis,
      @Value("${app.inventory.redis-gate.max-in-flight:32}") int maxInFlight,
      @Value("${app.inventory.redis-gate.lease-seconds:300}") long leaseSeconds,
      @Value("${app.inventory.redis-gate.wait-seconds:10}") long waitSeconds) {
    this.redis = redis;
    this.maxInFlight = maxInFlight;
    this.leaseSeconds = leaseSeconds;
    this.waitSeconds = waitSeconds;
  }

  public Lease acquire() {
    String token = UUID.randomUUID().toString();
    long endAt = System.nanoTime() + Duration.ofSeconds(waitSeconds).toNanos();
    while (System.nanoTime() < endAt) {
      long now = System.currentTimeMillis() / 1000;
      Long acquired = redis.execute(ACQUIRE, List.of(LEASE_KEY), Long.toString(now), token,
          Integer.toString(maxInFlight), Long.toString(now + leaseSeconds));
      if (Long.valueOf(1).equals(acquired)) return new Lease(token);
      try {
        Thread.sleep(50);
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("等待库存并发令牌时被中断", exception);
      }
    }
    throw new IllegalStateException("库存服务并发保护达到上限，消息保留在队列并将进入重试");
  }

  public final class Lease implements AutoCloseable {
    private final String token;
    private boolean closed;
    private Lease(String token) { this.token = token; }
    @Override public void close() {
      if (closed) return;
      closed = true;
      try {
        redis.execute(RELEASE, List.of(LEASE_KEY), token);
      } catch (RuntimeException exception) {
        // 令牌带租约，Redis 短暂不可用时由脚本自动清理，不能让已提交的 SQL 事务变成假失败。
        log.warn("Could not release Redis inventory gate token; lease will expire", exception);
      }
    }
  }
}
