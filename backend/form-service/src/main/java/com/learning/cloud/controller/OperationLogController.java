package com.learning.cloud.controller;

import com.learning.cloud.service.OperationLogService;
import com.learning.cloud.vo.OperationLogVo;
import com.learning.cloud.vo.PageVo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 审计信息仅允许具备用户管理权限的管理员分页查看。 */
@RestController
@RequestMapping("/api/logs")
public class OperationLogController {
  private final OperationLogService logs;
  public OperationLogController(OperationLogService logs) { this.logs = logs; }

  @GetMapping
  @PreAuthorize("hasAuthority('user:list')")
  public PageVo<OperationLogVo> page(@RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String keyword) {
    return logs.page(Math.max(page, 1), Math.min(Math.max(size, 1), 100), keyword);
  }
}
