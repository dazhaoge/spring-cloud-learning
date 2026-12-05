package com.learning.cloud.api;

import java.util.Map;

/** 所有 HTTP 服务共用的成功/错误响应信封，字段名与前端 requestClient 配置一致。 */
public record ApiResponse<T>(int code, T data, String message) {
  public static <T> ApiResponse<T> success(T data) {
    return new ApiResponse<>(0, data, "OK");
  }

  public static ApiResponse<Map<String, Object>> failure(int code, String message) {
    return new ApiResponse<>(code, Map.of(), message);
  }
}
