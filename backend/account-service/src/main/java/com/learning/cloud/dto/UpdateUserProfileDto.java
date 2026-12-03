package com.learning.cloud.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 更新本人资料的请求 DTO。 */
public record UpdateUserProfileDto(
    @NotBlank @Size(max = 120) String displayName,
    @Email @Size(max = 180) String email) {}
