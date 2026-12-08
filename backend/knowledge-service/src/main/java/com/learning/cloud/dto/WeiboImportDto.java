package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;

public record WeiboImportDto(@NotBlank String datasetId, @NotBlank String postId,
    @NotBlank String text, String url, @NotBlank String publishedAt) {}
