package com.learning.cloud.api;

/** 统一分页输入：页码从 1 开始，每页条数限制在 1 到 100。 */
public record PageQuery(int page, int size) {
  public static final int DEFAULT_PAGE = 1;
  public static final int DEFAULT_SIZE = 10;
  public static final int MAX_SIZE = 100;

  public PageQuery {
    page = Math.max(DEFAULT_PAGE, page);
    size = Math.min(MAX_SIZE, Math.max(1, size));
  }

  public static PageQuery of(int page, int size) {
    return new PageQuery(page, size);
  }
}
