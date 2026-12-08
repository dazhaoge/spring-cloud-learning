package com.learning.cloud.vo;

import java.time.LocalDateTime;

public record ConversationVo(String id, String title, String activeBranchId, LocalDateTime updatedAt) {}
