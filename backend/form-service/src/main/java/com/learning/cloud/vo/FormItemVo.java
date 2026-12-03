package com.learning.cloud.vo;

import com.learning.cloud.entity.DemoForm;
import java.time.LocalDateTime;

/** 表单列表和详情使用的响应 VO，不直接把数据库实体暴露给前端。 */
public record FormItemVo(Long id, String name, String description, LocalDateTime createdAt) {
  public static FormItemVo from(DemoForm form) {
    return new FormItemVo(form.getId(), form.getName(), form.getDescription(), form.getCreatedAt());
  }
}
