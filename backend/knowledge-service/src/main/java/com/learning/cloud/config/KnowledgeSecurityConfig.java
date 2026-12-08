package com.learning.cloud.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.security.KnowledgeJwtFilter;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class KnowledgeSecurityConfig {
  @Bean
  SecurityFilterChain knowledgeSecurity(HttpSecurity http, KnowledgeJwtFilter jwtFilter, ObjectMapper mapper) throws Exception {
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth.requestMatchers("/actuator/health").permitAll()
            .requestMatchers("/api/**").authenticated().anyRequest().permitAll())
        .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
          response.setStatus(401); response.setContentType(MediaType.APPLICATION_JSON_VALUE);
          mapper.writeValue(response.getOutputStream(), Map.of("code", 401, "data", Map.of(), "message", "未登录或令牌无效"));
        }))
        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class).build();
  }
}
