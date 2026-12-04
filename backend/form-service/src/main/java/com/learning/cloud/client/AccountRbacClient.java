package com.learning.cloud.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/** 通过 Nacos 服务名访问账号服务，不在表单服务中复制用户权限表。 */
@FeignClient(name = "account-service")
public interface AccountRbacClient {
  @GetMapping("/internal/rbac/authorities")
  List<String> authorities(@RequestParam("username") String username,
      @RequestHeader("X-Internal-Token") String internalToken);
}

