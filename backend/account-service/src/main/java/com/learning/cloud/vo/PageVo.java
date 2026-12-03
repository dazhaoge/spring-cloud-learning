package com.learning.cloud.vo;

import java.util.List;

/** 面向前端的分页响应格式。 */
public record PageVo<T>(List<T> items, long total, int page, int size) {}
