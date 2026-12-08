package com.learning.cloud.vo;

/** 只向前端公开由部署配置指定的知识库，不暴露 Dify API 凭据。 */
public record KnowledgeDatasetVo(String id, String name) {}
