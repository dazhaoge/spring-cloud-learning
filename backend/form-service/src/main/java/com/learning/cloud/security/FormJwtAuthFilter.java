package com.learning.cloud.security;

import com.learning.cloud.JwtService;
import com.learning.cloud.client.AccountRbacClient;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** 先验 JWT，再通过 OpenFeign 从账号服务读取最新权限。 */
@Component
public class FormJwtAuthFilter extends OncePerRequestFilter {
  private final JwtService jwt;
  private final AccountRbacClient accounts;
  private final String internalToken;

  public FormJwtAuthFilter(JwtService jwt, AccountRbacClient accounts,
      @Value("${app.internal-token:local-internal-token}") String internalToken) {
    this.jwt = jwt;
    this.accounts = accounts;
    this.internalToken = internalToken;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader("Authorization");
    if (header != null && header.startsWith("Bearer ")
        && SecurityContextHolder.getContext().getAuthentication() == null) {
      String username = jwt.subject(header.substring(7));
      if (username != null) {
        var authorities = accounts.authorities(username, internalToken).stream().map(SimpleGrantedAuthority::new).toList();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            username, null, authorities));
      }
    }
    chain.doFilter(request, response);
  }
}

