package com.learning.cloud.web;

import com.learning.cloud.api.ApiResponse;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** MVC 服务共用成功响应信封；内部 Feign 契约保留原始数据结构。 */
@ControllerAdvice
public class ApiResponseAdvice implements ResponseBodyAdvice<Object> {
  @Override
  public boolean supports(MethodParameter parameter, Class<? extends HttpMessageConverter<?>> converter) { return true; }

  @Override
  public Object beforeBodyWrite(Object body, MethodParameter parameter, MediaType type,
      Class<? extends HttpMessageConverter<?>> converter, ServerHttpRequest request, ServerHttpResponse response) {
    if (request.getURI().getPath().startsWith("/internal/") || body instanceof ApiResponse<?>
        || body instanceof SseEmitter || MediaType.TEXT_EVENT_STREAM.isCompatibleWith(type)) return body;
    return ApiResponse.success(body);
  }
}
