package com.learning.cloud.mybatis;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.learning.cloud.api.PageQuery;
import com.learning.cloud.api.PageResult;
import java.util.Objects;
import java.util.function.Function;

/**
 * 统一的 MyBatis-Plus 分页执行入口。
 * 简单查询可在回调中使用 BaseMapper + Wrapper；复杂查询可调用自定义 Mapper/XML。
 * 本类只负责分页生命周期，不隐藏业务筛选条件和 SQL。
 */
public final class MybatisPageHelper {
  private MybatisPageHelper() { }

  public static <T> PageResult<T> select(PageQuery request,
      Function<Page<T>, ? extends IPage<T>> queryExecutor) {
    PageQuery safeRequest = PageQuery.of(request.page(), request.size());
    Page<T> page = new Page<>(safeRequest.page(), safeRequest.size());
    IPage<T> result = Objects.requireNonNull(queryExecutor.apply(page), "分页 Mapper 结果不能为 null");
    PageQuery actualPage = PageQuery.of((int) result.getCurrent(), (int) result.getSize());
    return PageResult.of(result.getRecords(), result.getTotal(), actualPage);
  }
}
