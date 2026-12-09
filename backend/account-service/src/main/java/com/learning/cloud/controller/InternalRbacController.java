package com.learning.cloud.controller;

import com.learning.cloud.service.RbacService;
import com.learning.cloud.service.TokenRevocationService;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 仅供业务服务通过 OpenFeign 查询实时权限；Gateway 不转发 /internal/** 路径。 */
@RestController
@RequestMapping("/internal/rbac")
public class InternalRbacController {
  private final RbacService rbac;
  private final TokenRevocationService tokenRevocations;
  private final String internalToken;

  public InternalRbacController(RbacService rbac, TokenRevocationService tokenRevocations,
      @Value("${app.internal-token:local-internal-token}") String internalToken) {
    this.rbac = rbac;
    this.tokenRevocations = tokenRevocations;
    this.internalToken = internalToken;
  }

  @GetMapping("/authorities")
  public List<String> authorities(@RequestParam String username, @RequestHeader("X-Internal-Token") String supplied,
      @RequestHeader("X-Auth-Token-Fingerprint") String tokenFingerprint) {
    if (!Objects.equals(internalToken, supplied)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "服务凭据无效");
    }
    if (tokenRevocations.isFingerprintRevoked(tokenFingerprint)) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "令牌已退出登录");
    }
    if (!rbac.userExists(username)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
    return rbac.authorities(username);
  }
}
