package com.learning.cloud.service;

import com.learning.cloud.vo.SeckillResultVo;
import com.learning.cloud.entity.SeckillOrder;

public interface SeckillService {
  SeckillResultVo participate(long activityId, String username);
  long remainingStock(long activityId);
  long confirmedStock(long activityId);
  SeckillOrder getOrder(long orderId, String username);
}
