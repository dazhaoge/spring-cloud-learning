package com.learning.cloud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatSendDto(String conversationId, String branchId,
    @NotBlank @Size(max = 8000) String prompt) {}
