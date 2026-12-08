package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record WebsiteImportDto(@NotBlank String datasetId, @NotBlank String url) {}
