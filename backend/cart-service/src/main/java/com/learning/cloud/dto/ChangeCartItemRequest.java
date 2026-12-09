package com.learning.cloud.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ChangeCartItemRequest(@NotNull @Min(1) @Max(99) Integer quantity) {}
