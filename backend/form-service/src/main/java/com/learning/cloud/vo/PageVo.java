package com.learning.cloud.vo;

import java.util.List;

/** 面向前端的通用分页响应 VO。 */
public record PageVo<T>(List<T> items, long total, int page, int size) {}
