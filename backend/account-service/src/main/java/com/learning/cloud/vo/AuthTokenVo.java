package com.learning.cloud.vo;

public record AuthTokenVo(String accessToken, String tokenType, int expiresIn, String mode) {}
