package com.learning.cloud.dto;

import jakarta.validation.constraints.NotNull;

/** 前端只提交活动 ID；用户身份必须从已验证的登录态读取。 */
public record SeckillRequestDto(@NotNull Long activityId) {}
