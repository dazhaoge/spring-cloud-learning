package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DepartmentRequestDto(
    @NotNull Long organizationId,
    Long parentId,
    @NotBlank @Size(max = 80) String code,
    @NotBlank @Size(max = 120) String name,
    Integer sortOrder,
    Boolean enabled) {}
