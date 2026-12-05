package com.learning.cloud.web;

import com.learning.cloud.api.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/** MVC 服务共用异常映射；保留原 HTTP 状态码，并统一错误 JSON 字段。 */
@RestControllerAdvice
public class ApiExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ApiResponse<Map<String, Object>>> handleStatus(ResponseStatusException exception) {
    HttpStatusCode status = exception.getStatusCode();
    String message = exception.getReason() == null ? status.toString() : exception.getReason();
    return ResponseEntity.status(status).body(ApiResponse.failure(status.value(), message));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiResponse<Map<String, Object>>> handleForbidden(AccessDeniedException exception) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(ApiResponse.failure(HttpStatus.FORBIDDEN.value(), "权限不足"));
  }

  @ExceptionHandler(BindException.class)
  public ResponseEntity<ApiResponse<Map<String, Object>>> handleValidation(BindException exception) {
    String message = exception.getBindingResult().getFieldErrors().stream().findFirst()
        .map(error -> error.getField() + ": " + error.getDefaultMessage()).orElse("请求参数校验失败");
    return ResponseEntity.badRequest().body(ApiResponse.failure(HttpStatus.BAD_REQUEST.value(), message));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ApiResponse<Map<String, Object>>> handleConstraint(ConstraintViolationException exception) {
    return ResponseEntity.badRequest().body(ApiResponse.failure(HttpStatus.BAD_REQUEST.value(), exception.getMessage()));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiResponse<Map<String, Object>>> handleUnreadable(HttpMessageNotReadableException exception) {
    return ResponseEntity.badRequest().body(ApiResponse.failure(HttpStatus.BAD_REQUEST.value(), "请求体格式错误"));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Map<String, Object>>> handleUnexpected(Exception exception) {
    if (exception instanceof ErrorResponse error) {
      HttpStatusCode status = error.getStatusCode();
      String message = error.getBody().getDetail();
      return ResponseEntity.status(status).body(ApiResponse.failure(status.value(),
          message == null ? status.toString() : message));
    }
    log.error("Unhandled MVC request error", exception);
    return ResponseEntity.internalServerError()
        .body(ApiResponse.failure(HttpStatus.INTERNAL_SERVER_ERROR.value(), "服务器内部错误"));
  }
}
