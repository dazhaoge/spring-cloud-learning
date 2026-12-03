package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;

/** 登录接口的请求 DTO。 */
public record LoginDto(@NotBlank String username, @NotBlank String password, String mode) {}
