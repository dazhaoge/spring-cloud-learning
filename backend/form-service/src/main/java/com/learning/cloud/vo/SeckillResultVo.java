package com.learning.cloud.vo;

public record SeckillResultVo(boolean accepted, String message, Long orderId, Long remainingStock, String status) {}
