package com.learning.cloud.controller;

import com.learning.cloud.dto.LoginDto;
import com.learning.cloud.dto.OAuthTokenRequestDto;
import com.learning.cloud.service.AccountAuthService;
import com.learning.cloud.service.RbacService;
import com.learning.cloud.service.TokenRevocationService;
import com.learning.cloud.vo.AuthTokenVo;
import com.learning.cloud.JwtService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 教学用 JWT 登录和模拟统一认证授权码流程。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final JwtService jwtService;
  private final RbacService rbacService;
  private final AccountAuthService accountAuthService;
  private final TokenRevocationService tokenRevocations;

  public AuthController(JwtService jwtService, RbacService rbacService, AccountAuthService accountAuthService,
      TokenRevocationService tokenRevocations) {
    this.jwtService = jwtService;
    this.rbacService = rbacService;
    this.accountAuthService = accountAuthService;
    this.tokenRevocations = tokenRevocations;
  }

  @PostMapping("/login")
  public AuthTokenVo login(@Valid @RequestBody LoginDto body) {
    if (!accountAuthService.authenticate(body.username(), body.password())) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
    }
    return new AuthTokenVo(jwtService.issue(body.username()), "Bearer", 3600,
        body.mode() == null || body.mode().isBlank() ? "jwt" : body.mode());
  }

  /** Revoke the current bearer token until its normal expiry; callers must send Authorization: Bearer. */
  @PostMapping("/logout")
  public ResponseEntity<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String header,
      @AuthenticationPrincipal String username) {
    if (header == null || !header.startsWith("Bearer ")) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "缺少有效的 Bearer Token");
    }
    String token = header.substring(7);
    if (!username.equals(jwtService.subject(token))) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "令牌无效");
    }
    tokenRevocations.revoke(token);
    return ResponseEntity.noContent().build();
  }

  /** Vben 登录后读取当前用户的权限码，用于按钮级访问控制。 */
  @GetMapping("/codes")
  public List<String> codes(@AuthenticationPrincipal String username) {
    return rbacService.permissions(username);
  }

  @GetMapping("/oauth2/authorize")
  public Map<String, Object> authorize() {
    return Map.of("authorizationUrl", "/api/auth/oauth2/mock-consent?client_id=learning-ui",
        "message", "模拟统一认证授权入口");
  }

  @PostMapping("/oauth2/mock-consent")
  public Map<String, Object> consent() {
    return Map.of("code", "demo-auth-code", "state", "learning-state");
  }

  @PostMapping("/oauth2/token")
  public AuthTokenVo exchange(@RequestBody OAuthTokenRequestDto body) {
    if (!"demo-auth-code".equals(body.code())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效授权码");
    }
    return new AuthTokenVo(jwtService.issue("admin"), "Bearer", 3600, "authorization_code");
  }
}
