package com.learning.cloud.config;
import java.util.Map;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** Vben 默认响应拦截器读取 code/data；统一封装让前后端约定只有一处。 */
@ControllerAdvice
public class ApiResponseAdvice implements ResponseBodyAdvice<Object> {
 @Override public boolean supports(MethodParameter p,Class<? extends HttpMessageConverter<?>> c){return true;}
 @Override public Object beforeBodyWrite(Object body,MethodParameter p,MediaType type,Class<? extends HttpMessageConverter<?>> converter,ServerHttpRequest request,ServerHttpResponse response){
   // OpenFeign 的内部契约返回原始 DTO，避免把 List 包进 Vben 的 code/data 信封。
   if (request.getURI().getPath().startsWith("/internal/")) return body;
   if(body instanceof Map<?,?> map && (map.containsKey("status") || (map.containsKey("code") && map.containsKey("data")))) return body;
   return Map.of("code",0,"data",body==null?Map.of():body,"message","OK");
 }
}


