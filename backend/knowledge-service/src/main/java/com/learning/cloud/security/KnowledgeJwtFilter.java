package com.learning.cloud.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.JwtService;
import com.learning.cloud.client.AccountRbacClient;
import com.learning.cloud.web.RbacJwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Loads live permission codes from account-service after validating the user's JWT. */
@Component
public class KnowledgeJwtFilter extends RbacJwtAuthenticationFilter {
  public KnowledgeJwtFilter(JwtService jwt, AccountRbacClient accounts,
      @Value("${app.internal-token:local-internal-token}") String internalToken, ObjectMapper json) {
    super(jwt, accounts, internalToken, json);
  }
}
