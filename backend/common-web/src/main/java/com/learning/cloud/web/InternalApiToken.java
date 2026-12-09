package com.learning.cloud.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Validates service-to-service HTTP calls; internal endpoints are never trusted by path alone. */
@Component
public class InternalApiToken {
  private final String expected;

  public InternalApiToken(@Value("${app.internal-token:local-internal-token}") String expected) {
    this.expected = expected;
  }

  public void require(String supplied) {
    if (supplied == null || !expected.equals(supplied)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "内部服务凭据无效");
    }
  }
}
