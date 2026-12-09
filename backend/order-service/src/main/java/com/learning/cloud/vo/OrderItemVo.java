package com.learning.cloud.vo;

import java.math.BigDecimal;

public record OrderItemVo(long productId, String sku, String name, BigDecimal price,
    int quantity, BigDecimal lineAmount) {}
