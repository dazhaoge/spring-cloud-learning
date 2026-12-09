package com.learning.cloud.security;

import com.learning.cloud.JwtService;
import com.learning.cloud.service.RbacService;
import com.learning.cloud.service.TokenRevocationService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 验证 Bearer token，并从数据库加载用户当前角色与权限，权限变更无需等待 token 过期。
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final RbacService rbacService;
    private final TokenRevocationService tokenRevocations;

    public JwtAuthFilter(JwtService jwtService, RbacService rbacService, TokenRevocationService tokenRevocations) {
        this.jwtService = jwtService;
        this.rbacService = rbacService;
        this.tokenRevocations = tokenRevocations;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7);
            String username = jwtService.subject(token);
            if (username != null && !tokenRevocations.isRevoked(token) && rbacService.userExists(username)) {
                var authentication = new UsernamePasswordAuthenticationToken(
                        username, null, rbacService.authorities(username).stream()
                        .map(org.springframework.security.core.authority.SimpleGrantedAuthority::new).toList());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        chain.doFilter(request, response);
    }
}


