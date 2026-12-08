package com.learning.cloud.service;

import com.learning.cloud.vo.JvmGcCollectorVo;
import com.learning.cloud.vo.JvmMetricsVo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.util.List;
import org.springframework.stereotype.Service;

/** 读取 JVM 标准 MXBean 指标，用于观察堆内存与 GC 趋势。 */
@Service
public class JvmMetricsService {
  public JvmMetricsVo snapshot() {
    MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
    RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
    MemoryUsage heap = memory.getHeapMemoryUsage();
    MemoryUsage nonHeap = memory.getNonHeapMemoryUsage();
    long max = heap.getMax();
    Double heapUsagePercent = max <= 0 ? null : heap.getUsed() * 100.0 / max;
    List<JvmGcCollectorVo> collectors = ManagementFactory.getGarbageCollectorMXBeans().stream()
        .map(JvmMetricsService::toCollectorVo)
        .toList();

    return new JvmMetricsVo(System.getProperty("java.version"), System.getProperty("java.vm.name"),
        Runtime.getRuntime().availableProcessors(), runtime.getUptime(), heap.getUsed(),
        heap.getCommitted(), max, heapUsagePercent, nonHeap.getUsed(), collectors);
  }

  private static JvmGcCollectorVo toCollectorVo(GarbageCollectorMXBean collector) {
    return new JvmGcCollectorVo(collector.getName(), collector.getCollectionCount(),
        collector.getCollectionTime());
  }
}
