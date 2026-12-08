package com.learning.cloud.vo;

import java.time.LocalDateTime;
import java.util.List;

public record ChatMessageVo(String id, String branchId, String parentMessageId, String role,
    String content, String status, LocalDateTime createdAt, List<ChatSourceVo> sources) {}
