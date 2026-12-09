package com.learning.cloud.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderVo(String orderNo, String status, BigDecimal totalAmount,
    LocalDateTime paymentDeadline, LocalDateTime createdAt, List<OrderItemVo> items) {}
