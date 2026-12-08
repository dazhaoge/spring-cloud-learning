package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatEditDto(@NotBlank @Size(max = 8000) String prompt) {}
