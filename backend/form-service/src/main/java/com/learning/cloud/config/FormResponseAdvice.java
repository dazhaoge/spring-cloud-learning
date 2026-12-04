package com.learning.cloud.config;

import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** 保持表单服务与 Vben 的统一 code/data 响应约定。 */
@ControllerAdvice
public class FormResponseAdvice implements ResponseBodyAdvice<Object> {
  @Override public boolean supports(MethodParameter p, Class<? extends HttpMessageConverter<?>> c) { return true; }
  @Override public Object beforeBodyWrite(Object body, MethodParameter p, MediaType t,
      Class<? extends HttpMessageConverter<?>> c, ServerHttpRequest request, ServerHttpResponse response) {
    if (body instanceof Map<?, ?> map && (map.containsKey("status") || (map.containsKey("code") && map.containsKey("data")))) return body;
    return Map.of("code", 0, "data", body == null ? Map.of() : body, "message", "OK");
  }
}

