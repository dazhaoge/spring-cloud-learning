package com.learning.cloud.vo;

import java.util.List;

/** 安全只读指标，不主动触发垃圾回收。 */
public record JvmMetricsVo(
    String javaVersion,
    String vmName,
    int availableProcessors,
    long uptimeMs,
    long heapUsedBytes,
    long heapCommittedBytes,
    long heapMaxBytes,
    Double heapUsagePercent,
    long nonHeapUsedBytes,
    List<JvmGcCollectorVo> collectors) {}
