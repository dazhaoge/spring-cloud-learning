package com.learning.cloud.controller;

import java.time.LocalDateTime;

/** 返回订单状态，不暴露订单持有人的账号信息。 */
public record SeckillOrderStatusVo(Long orderId, Long activityId, String status, LocalDateTime createdAt) {}
