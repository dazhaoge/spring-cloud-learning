package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 新建和编辑表单的请求 DTO。 */
public record FormSaveDto(@NotBlank @Size(max = 120) String name, String description) {}
