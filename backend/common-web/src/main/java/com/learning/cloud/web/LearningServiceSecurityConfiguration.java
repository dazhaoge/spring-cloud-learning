package com.learning.cloud.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.JwtService;
import com.learning.cloud.client.AccountRbacClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** Shared stateless JWT + live RBAC boundary for independently deployed business services. */
@Configuration
@EnableMethodSecurity
@ConditionalOnProperty(prefix = "learning.services.shared-rbac", name = "enabled", havingValue = "true")
public class LearningServiceSecurityConfiguration {
  @Bean
  SecurityFilterChain learningServiceSecurity(HttpSecurity http, JwtService jwt,
      AccountRbacClient accounts, ObjectMapper json,
      @Value("${app.internal-token:local-internal-token}") String internalToken) throws Exception {
    var jwtFilter = new RbacJwtAuthenticationFilter(jwt, accounts, internalToken, json);
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health", "/internal/**").permitAll()
            .requestMatchers("/api/**").authenticated().anyRequest().permitAll())
        .exceptionHandling(errors -> errors
            .authenticationEntryPoint((request, response, exception) -> {
              response.setStatus(401);
              response.setContentType(MediaType.APPLICATION_JSON_VALUE);
              json.writeValue(response.getOutputStream(), java.util.Map.of(
                  "code", 401, "data", java.util.Map.of(), "message", "未登录或令牌无效"));
            })
            .accessDeniedHandler((request, response, exception) -> {
              response.setStatus(403);
              response.setContentType(MediaType.APPLICATION_JSON_VALUE);
              json.writeValue(response.getOutputStream(), java.util.Map.of(
                  "code", 403, "data", java.util.Map.of(), "message", "权限不足"));
            }))
        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
  }
}
