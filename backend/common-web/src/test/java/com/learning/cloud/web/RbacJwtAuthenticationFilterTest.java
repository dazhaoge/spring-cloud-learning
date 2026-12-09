package com.learning.cloud.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.JwtService;
import com.learning.cloud.client.AccountRbacClient;
import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.core.context.SecurityContextHolder;

class RbacJwtAuthenticationFilterTest {
  private static final String SECRET = "unit-test-secret";

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void installsLiveAuthoritiesReturnedByAccountService() throws Exception {
    JwtService jwt = new JwtService(SECRET, new ObjectMapper());
    AccountRbacClient accounts = mock(AccountRbacClient.class);
    when(accounts.authorities(eq("admin"), eq("internal-secret"), anyString()))
        .thenReturn(List.of("ROLE_ADMIN", "ai:chat"));
    RbacJwtAuthenticationFilter filter = new RbacJwtAuthenticationFilter(jwt, accounts, "internal-secret",
        new ObjectMapper());
    MockHttpServletRequest request = authenticatedRequest(jwt, "admin");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    var authentication = SecurityContextHolder.getContext().getAuthentication();
    assertThat(authentication.getName()).isEqualTo("admin");
    assertThat(authentication.getAuthorities()).extracting("authority")
        .containsExactly("ROLE_ADMIN", "ai:chat");
    verify(accounts).authorities(eq("admin"), eq("internal-secret"), anyString());
  }

  @Test
  void failsClosedWhenAccountServiceCannotReturnCurrentPermissions() throws Exception {
    JwtService jwt = new JwtService(SECRET, new ObjectMapper());
    AccountRbacClient accounts = mock(AccountRbacClient.class);
    when(accounts.authorities(eq("admin"), eq("internal-secret"), anyString()))
        .thenThrow(new IllegalStateException("offline"));
    RbacJwtAuthenticationFilter filter = new RbacJwtAuthenticationFilter(jwt, accounts, "internal-secret",
        new ObjectMapper());
    MockHttpServletRequest request = authenticatedRequest(jwt, "admin");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(503);
    assertThat(response.getContentAsString()).contains("账号权限服务暂时不可用");
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  private MockHttpServletRequest authenticatedRequest(JwtService jwt, String username) {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/ai/conversations");
    request.addHeader("Authorization", "Bearer " + jwt.issue(username));
    return request;
  }
}
