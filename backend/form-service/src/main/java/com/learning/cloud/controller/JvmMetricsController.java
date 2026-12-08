package com.learning.cloud.controller;

import com.learning.cloud.service.JvmMetricsService;
import com.learning.cloud.vo.JvmMetricsVo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 安全只读的 JVM 指标示例；Full GC 诊断不会由该接口主动触发。 */
@RestController
@RequestMapping("/api/jvm-demo")
public class JvmMetricsController {
  private final JvmMetricsService metrics;

  public JvmMetricsController(JvmMetricsService metrics) { this.metrics = metrics; }

  @GetMapping("/metrics")
  @PreAuthorize("hasAuthority('form:read')")
  public JvmMetricsVo metrics() { return metrics.snapshot(); }
}
