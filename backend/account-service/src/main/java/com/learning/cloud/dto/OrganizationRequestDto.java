package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizationRequestDto(
    @NotBlank @Size(max = 80) String code,
    @NotBlank @Size(max = 120) String name,
    Long parentId,
    Integer sortOrder,
    Boolean enabled) {}
