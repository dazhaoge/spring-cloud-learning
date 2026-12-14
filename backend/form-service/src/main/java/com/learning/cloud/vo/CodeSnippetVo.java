package com.learning.cloud.vo;

import com.learning.cloud.entity.CodeSnippet;
import java.time.LocalDateTime;

/** 对外返回的代码记录，不暴露 owner、逻辑删除标志等持久化字段。 */
public record CodeSnippetVo(Long id, String title, String description, String language, String sourceCode,
    LocalDateTime createdAt, LocalDateTime updatedAt) {
  public static CodeSnippetVo from(CodeSnippet snippet) {
    return new CodeSnippetVo(snippet.getId(), snippet.getTitle(), snippet.getDescription(), snippet.getLanguage(),
        snippet.getSourceCode(), snippet.getCreatedAt(), snippet.getUpdatedAt());
  }
}
