package com.learning.cloud.dto;

/** 代码列表分页条件；页码和条数会由统一 PageQuery 进行边界收敛。 */
public record CodeSnippetPageQueryDto(Integer page, Integer size, String keyword, String language) {}
