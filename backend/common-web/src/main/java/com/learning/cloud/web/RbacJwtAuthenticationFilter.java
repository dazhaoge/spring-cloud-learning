package com.learning.cloud.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.JwtService;
import com.learning.cloud.client.AccountRbacClient;
import feign.FeignException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Validates the JWT, then loads live roles and permission codes through the account service. */
public class RbacJwtAuthenticationFilter extends OncePerRequestFilter {
  private final JwtService jwt;
  private final AccountRbacClient accounts;
  private final String internalToken;
  private final ObjectMapper json;

  public RbacJwtAuthenticationFilter(JwtService jwt, AccountRbacClient accounts, String internalToken,
      ObjectMapper json) {
    this.jwt = jwt;
    this.accounts = accounts;
    this.internalToken = internalToken;
    this.json = json;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader("Authorization");
    if (header == null || !header.startsWith("Bearer ")
        || SecurityContextHolder.getContext().getAuthentication() != null) {
      chain.doFilter(request, response);
      return;
    }

    String username = jwt.subject(header.substring(7));
    if (username == null) {
      chain.doFilter(request, response);
      return;
    }

    List<String> codes;
    try {
      codes = accounts.authorities(username, internalToken, jwt.fingerprint(header.substring(7)));
    } catch (FeignException.Unauthorized revokedToken) {
      chain.doFilter(request, response);
      return;
    } catch (FeignException.NotFound missingUser) {
      chain.doFilter(request, response);
      return;
    } catch (RuntimeException accountUnavailable) {
      response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      json.writeValue(response.getOutputStream(), Map.of("code", 503, "data", Map.of(),
          "message", "账号权限服务暂时不可用"));
      return;
    }

    var authorities = codes.stream().map(SimpleGrantedAuthority::new).toList();
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken(username, null, authorities));
    chain.doFilter(request, response);
  }
}
