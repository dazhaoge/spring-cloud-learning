package com.learning.cloud.controller;

import com.learning.cloud.service.RbacService;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Vben 初始化当前用户信息，角色与权限由 RBAC Service 聚合。
 */
@RestController
@RequestMapping("/api/user")
public class VbenUserController {
    private final RbacService rbac;

    public VbenUserController(RbacService rbac) {
        this.rbac = rbac;
    }

    @GetMapping("/info")
    public Map<String, Object> info(@AuthenticationPrincipal String username) {
        return rbac.userInfo(username);
    }
}
