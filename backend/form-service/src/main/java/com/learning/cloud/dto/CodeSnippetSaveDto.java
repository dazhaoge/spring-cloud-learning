package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 新建或编辑代码练习的请求 DTO；只接受纯文本 JS/TS 源码。 */
public record CodeSnippetSaveDto(
    @NotBlank @Size(max = 120) String title,
    @Size(max = 2000) String description,
    @NotBlank @Pattern(regexp = "javascript|typescript") String language,
    @NotBlank @Size(max = 100_000) String sourceCode) {}
