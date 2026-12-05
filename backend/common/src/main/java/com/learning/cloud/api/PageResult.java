package com.learning.cloud.api;

import java.util.List;
import java.util.function.Function;

/** 统一分页契约：页码从 1 开始，size 为每页条数，total 为符合条件的总数。 */
public record PageResult<T>(List<T> items, long total, int page, int size, long totalPages) {
  public PageResult {
    items = items == null ? List.of() : List.copyOf(items);
    page = Math.max(1, page);
    size = Math.max(1, size);
    total = Math.max(0, total);
    totalPages = total == 0 ? 0 : (total + size - 1) / size;
  }

  public static <T> PageResult<T> of(List<T> items, long total, int page, int size) {
    return of(items, total, PageQuery.of(page, size));
  }

  public static <T> PageResult<T> of(List<T> items, long total, PageQuery query) {
    return new PageResult<>(items, total, query.page(), query.size(), 0);
  }

  public <R> PageResult<R> map(Function<T, R> mapper) {
    return PageResult.of(items.stream().map(mapper).toList(), total, new PageQuery(page, size));
  }
}
