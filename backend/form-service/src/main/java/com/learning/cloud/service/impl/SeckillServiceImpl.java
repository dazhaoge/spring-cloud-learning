package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.config.RabbitMqConfig;
import com.learning.cloud.dto.SeckillOrderCreatedEvent;
import com.learning.cloud.entity.SeckillOrder;
import com.learning.cloud.mapper.SeckillOrderMapper;
import com.learning.cloud.mapper.SeckillActivityMapper;
import com.learning.cloud.service.SeckillService;
import com.learning.cloud.service.OperationLogService;
import com.learning.cloud.vo.SeckillResultVo;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

/** Redis Lua 防超卖，订单先落库为 PENDING，再由 RabbitMQ 消费者异步处理。 */
@Service
public class SeckillServiceImpl implements SeckillService {
  private static final DefaultRedisScript<Long> RESERVE_SCRIPT = new DefaultRedisScript<>("""
      local stock = tonumber(redis.call('GET', KEYS[1]) or '-1')
      if stock < 0 then return -2 end
      if stock == 0 then return -1 end
      if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then return -3 end
      redis.call('DECR', KEYS[1])
      redis.call('SADD', KEYS[2], ARGV[1])
      return stock - 1
      """, Long.class);
  private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>("""
      if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
        redis.call('SREM', KEYS[2], ARGV[1])
        redis.call('INCR', KEYS[1])
      end
      return 1
      """, Long.class);

  private final StringRedisTemplate redis;
  private final SeckillOrderMapper mapper;
  private final RabbitTemplate rabbit;
  private final OperationLogService logs;
  private final SeckillActivityMapper activities;
  public SeckillServiceImpl(SeckillOrderMapper mapper, StringRedisTemplate redis, RabbitTemplate rabbit,
      OperationLogService logs, SeckillActivityMapper activities) {
    this.mapper = mapper;
    this.redis = redis;
    this.rabbit = rabbit;
    this.logs = logs;
    this.activities = activities;
  }

  @Override public SeckillResultVo participate(long activityId, String username) {
    String stockKey = "seckill:activity:" + activityId + ":stock";
    String buyersKey = "seckill:activity:" + activityId + ":buyers";
    Long remaining = redis.execute(RESERVE_SCRIPT, List.of(stockKey, buyersKey), username);
    if (remaining == null) throw new IllegalStateException("Redis did not return a reservation result");
    if (remaining == -2) return rejected(username, activityId, "活动不存在或未开始", "REJECTED");
    if (remaining == -1) return rejected(username, activityId, "库存不足", "SOLD_OUT");
    if (remaining == -3) return rejected(username, activityId, "每人限购一件", "DUPLICATE");

    SeckillOrder order = mapper.selectOne(Wrappers.<SeckillOrder>lambdaQuery()
        .eq(SeckillOrder::getActivityId, activityId).eq(SeckillOrder::getUsername, username));
    if (order != null && !"FAILED".equals(order.getStatus())) {
      redis.execute(RELEASE_SCRIPT, List.of(stockKey, buyersKey), username);
      return rejected(username, activityId, "每人限购一件", "DUPLICATE");
    }
    boolean retry = order != null;
    if (!retry) {
      order = new SeckillOrder();
      order.setActivityId(activityId);
      order.setUsername(username);
    }
    order.setStatus("PENDING");
    try {
      if (retry) mapper.updateById(order);
      else mapper.insert(order);
      CorrelationData confirm = new CorrelationData("seckill-order-" + order.getId());
      rabbit.convertAndSend(RabbitMqConfig.EXCHANGE, RabbitMqConfig.ROUTING_KEY,
          new SeckillOrderCreatedEvent(order.getId()), confirm);
      CorrelationData.Confirm result = confirm.getFuture().get(5, TimeUnit.SECONDS);
      if (!result.isAck() || confirm.getReturned() != null) {
        throw new IllegalStateException("RabbitMQ 未确认消息送达");
      }
      logs.record(username, "秒杀下单", "活动 " + activityId + "，订单 " + order.getId(), "PENDING");
      return new SeckillResultVo(true, "已受理，订单正在异步处理中", order.getId(), remaining, "PENDING");
    } catch (Exception ex) {
      if (order.getId() != null) {
        // CAS 与消费者竞争终态：只有 PENDING -> FAILED 的一方能进行库存补偿。
        int markedFailed = mapper.update(null, Wrappers.<SeckillOrder>lambdaUpdate()
            .eq(SeckillOrder::getId, order.getId()).eq(SeckillOrder::getStatus, "PENDING")
            .set(SeckillOrder::getStatus, "FAILED"));
        if (markedFailed == 0) {
          SeckillOrder latest = mapper.selectById(order.getId());
          if (latest != null && "SUCCEEDED".equals(latest.getStatus())) {
            return new SeckillResultVo(true, "订单已成功处理", order.getId(), remaining, "SUCCEEDED");
          }
        }
      }
      // Lua 幂等释放：只在用户仍占有本次预扣时回补一次。
      redis.execute(RELEASE_SCRIPT, List.of(stockKey, buyersKey), username);
      logs.record(username, "秒杀下单", "活动 " + activityId + "，RabbitMQ 投递失败", "FAILED_STOCK_RELEASED");
      throw new IllegalStateException("订单未能进入消息队列，请稍后重试", ex);
    }
  }

  private SeckillResultVo rejected(String username, long activityId, String reason, String status) {
    logs.record(username, "秒杀下单", "活动 " + activityId + "，" + reason, status);
    return new SeckillResultVo(false, reason, null, status.equals("SOLD_OUT") ? 0L : null, status);
  }

  @Override public long remainingStock(long activityId) {
    String value = redis.opsForValue().get("seckill:activity:" + activityId + ":stock");
    if (value == null) throw new IllegalArgumentException("活动不存在或未开始");
    return Long.parseLong(value);
  }

  @Override public long confirmedStock(long activityId) {
    Long stock = activities.findStock(activityId);
    if (stock == null) throw new IllegalArgumentException("活动不存在或未开始");
    return stock;
  }

  @Override public SeckillOrder getOrder(long orderId, String username) {
    SeckillOrder order = mapper.selectById(orderId);
    if (order == null || !username.equals(order.getUsername())) throw new IllegalArgumentException("找不到此订单");
    return order;
  }
}
