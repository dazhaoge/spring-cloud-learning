package com.learning.cloud.vo;

import java.time.LocalDateTime;

public record OperationLogVo(Long id, String username, String action, String detail,
    String result, LocalDateTime createdAt) {}
