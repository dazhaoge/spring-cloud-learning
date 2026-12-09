package com.learning.cloud.entity;

public record OrderOutbox(long id, String eventId, String eventType, String aggregateId,
    String payload, String status, int attempts) {}
