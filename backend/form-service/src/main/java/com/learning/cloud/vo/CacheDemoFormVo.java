package com.learning.cloud.vo;

import java.time.LocalDateTime;

public record CacheDemoFormVo(long id, String name, String description, LocalDateTime createdAt,
    boolean fromCache, boolean found) {}
