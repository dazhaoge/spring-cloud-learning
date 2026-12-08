package com.learning.cloud.vo;

import java.time.LocalDateTime;

/** Minimal source metadata shown in the knowledge management table; never exposes content hashes or raw text. */
public record KnowledgeSourceVo(String id, String datasetId, String sourceType, String title, String url,
    LocalDateTime publishedAt, LocalDateTime importedAt, LocalDateTime expiresAt, String status) {}
