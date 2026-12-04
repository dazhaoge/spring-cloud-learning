package com.learning.cloud.service.impl;

import com.learning.cloud.config.RabbitMqConfig;
import com.learning.cloud.dto.SeckillOrderCreatedEvent;
import com.learning.cloud.entity.SeckillOrder;
import com.learning.cloud.mapper.SeckillOrderMapper;
import com.learning.cloud.service.OperationLogService;
import java.util.List;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/** 幂等消费者：只有 PENDING 订单会被更新，重复投递不会重复创建订单。 */
@Component
public class SeckillOrderConsumer {
  private static final DefaultRedisScript<Long> COMPENSATE_SCRIPT = new DefaultRedisScript<>("""
      if redis.call('SETNX', KEYS[3], '1') == 1 then
        if redis.call('SREM', KEYS[2], ARGV[1]) == 1 then redis.call('INCR', KEYS[1]) end
      end
      return 1
      """, Long.class);
  private final SeckillOrderMapper mapper;
  private final StringRedisTemplate redis;
  private final OperationLogService logs;
  private final SeckillOrderProcessor processor;
  public SeckillOrderConsumer(SeckillOrderMapper mapper, StringRedisTemplate redis, OperationLogService logs,
      SeckillOrderProcessor processor) {
    this.mapper = mapper;
    this.redis = redis;
    this.logs = logs;
    this.processor = processor;
  }

  @RabbitListener(queues = RabbitMqConfig.QUEUE)
  public void createOrder(SeckillOrderCreatedEvent event) {
    SeckillOrder order = mapper.selectById(event.orderId());
    if (order == null) return;
    String status = processor.confirmOrder(order.getId());
    if ("SUCCEEDED".equals(status)) {
      logs.record(order.getUsername(), "秒杀订单处理", "活动 " + order.getActivityId() + "，订单 " + order.getId(), "SUCCEEDED");
    } else {
      compensate(order);
    }
  }

  /** 多次重试仍失败时进入死信队列；标记失败并通过 Redis Lua 只回补一次库存。 */
  @RabbitListener(queues = RabbitMqConfig.DEAD_QUEUE, containerFactory = "deadLetterListenerFactory")
  public void compensateFailedOrder(SeckillOrderCreatedEvent event) {
    SeckillOrder order = mapper.selectById(event.orderId());
    if (order == null || "SUCCEEDED".equals(order.getStatus())) return;
    if (!"FAILED".equals(order.getStatus())) {
      mapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<SeckillOrder>lambdaUpdate()
          .eq(SeckillOrder::getId, order.getId()).eq(SeckillOrder::getStatus, "PENDING")
          .set(SeckillOrder::getStatus, "FAILED"));
      order = mapper.selectById(order.getId());
      if (order == null || "SUCCEEDED".equals(order.getStatus())) return;
    }
    compensate(order);
  }

  private void compensate(SeckillOrder order) {
    String prefix = "seckill:activity:" + order.getActivityId();
    redis.execute(COMPENSATE_SCRIPT, List.of(prefix + ":stock", prefix + ":buyers",
        prefix + ":compensated:" + order.getId()), order.getUsername());
    logs.record(order.getUsername(), "秒杀库存补偿", "活动 " + order.getActivityId() + "，订单 " + order.getId(), "FAILED_STOCK_RELEASED");
  }
}
