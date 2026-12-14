package com.learning.cloud.dto;

/** Persisted by the producing service's Outbox and delivered through RabbitMQ. */
public record NotificationPushEvent(String eventId, String username, String title,
    String message, String link) {}
