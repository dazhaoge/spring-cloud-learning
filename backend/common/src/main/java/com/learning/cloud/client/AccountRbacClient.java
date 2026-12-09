package com.learning.cloud.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/** Reads current user authorities from the account service; business services never copy RBAC tables. */
@FeignClient(name = "account-service")
public interface AccountRbacClient {
  @GetMapping("/internal/rbac/authorities")
  List<String> authorities(@RequestParam("username") String username,
      @RequestHeader("X-Internal-Token") String internalToken,
      @RequestHeader("X-Auth-Token-Fingerprint") String tokenFingerprint);
}
