package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.entity.SeckillOrder;
import com.learning.cloud.mapper.SeckillActivityMapper;
import com.learning.cloud.mapper.SeckillOrderMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 在同一个 MySQL 事务中扣最终库存并确认订单；任一步失败都会回滚两项数据库变更。 */
@Service
public class SeckillOrderProcessor {
  private final SeckillOrderMapper orders;
  private final SeckillActivityMapper activities;
  public SeckillOrderProcessor(SeckillOrderMapper orders, SeckillActivityMapper activities) {
    this.orders = orders;
    this.activities = activities;
  }

  @Transactional
  public String confirmOrder(long orderId) {
    SeckillOrder order = orders.selectById(orderId);
    if (order == null || "SUCCEEDED".equals(order.getStatus())) return "SUCCEEDED";
    if ("FAILED".equals(order.getStatus())) return "FAILED";

    // 先用数据库条件更新抢占消费权，重复消息不会重复扣减活动库存。
    int claimed = orders.update(null, Wrappers.<SeckillOrder>lambdaUpdate().eq(SeckillOrder::getId, orderId)
        .eq(SeckillOrder::getStatus, "PENDING").set(SeckillOrder::getStatus, "PROCESSING"));
    if (claimed == 0) {
      SeckillOrder latest = orders.selectById(orderId);
      return latest == null ? "FAILED" : latest.getStatus();
    }

    // 这条有条件的 SQL 是最终库存判定，stock 永远不会小于 0。
    if (activities.decrementStockIfAvailable(order.getActivityId()) == 0) {
      orders.update(null, Wrappers.<SeckillOrder>lambdaUpdate().eq(SeckillOrder::getId, orderId)
          .eq(SeckillOrder::getStatus, "PROCESSING").set(SeckillOrder::getStatus, "FAILED"));
      return "FAILED";
    }

    int changed = orders.update(null, Wrappers.<SeckillOrder>lambdaUpdate().eq(SeckillOrder::getId, orderId)
        .eq(SeckillOrder::getStatus, "PROCESSING").set(SeckillOrder::getStatus, "SUCCEEDED"));
    if (changed == 0) {
      // 订单被并发补偿或重复消费已处理；抛异常使上面的库存扣减随事务回滚。
      throw new IllegalStateException("订单状态已被其他处理流程更新");
    }
    return "SUCCEEDED";
  }
}
