package com.learning.cloud.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(@NotNull @Min(1) Long productId,
    @NotNull @Min(1) @Max(99) Integer quantity) {}
