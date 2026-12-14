package com.learning.cloud.vo;

import java.time.LocalDateTime;

public record NotificationVo(long id, String eventId, String title, String message,
    String link, boolean isRead, LocalDateTime createdAt) {}
