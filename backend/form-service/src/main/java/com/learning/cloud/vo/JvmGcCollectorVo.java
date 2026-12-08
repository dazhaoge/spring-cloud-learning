package com.learning.cloud.vo;

/** JVM 暴露的一个 GC 收集器累计指标；数值为进程启动后的累计值。 */
public record JvmGcCollectorVo(String name, long collectionCount, long collectionTimeMs) {}
