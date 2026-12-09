package com.learning.cloud.vo;

import java.math.BigDecimal;

public record ProductItemVo(Long id, String sku, String name, String description,
    BigDecimal price, Long priceVersion, String status) {}
