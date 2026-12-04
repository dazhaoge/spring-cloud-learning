package com.learning.cloud.dto;

import java.io.Serializable;

/** MQ 消息只传订单主键；消费者回查数据库获得权威业务数据。 */
public record SeckillOrderCreatedEvent(Long orderId) implements Serializable {}
