package com.learning.cloud.controller;

import com.learning.cloud.dto.PermissionAssignmentDto;
import com.learning.cloud.dto.RoleAssignmentDto;
import com.learning.cloud.dto.UserOrganizationRoleAssignmentDto;
import com.learning.cloud.service.RbacAdminService;
import com.learning.cloud.vo.RbacOverviewVo;
import com.learning.cloud.vo.UserOrganizationRoleAssignmentVo;
import jakarta.validation.Valid;

import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员接口保持薄 Controller，角色/权限规则由 RbacAdminService 负责。
 */
@RestController
@RequestMapping("/api/admin/rbac")
@PreAuthorize("hasAuthority('rbac:manage')")
public class RbacAdminController {
    private final RbacAdminService rbacAdmin;

    public RbacAdminController(RbacAdminService rbacAdmin) {
        this.rbacAdmin = rbacAdmin;
    }

    @GetMapping
    public RbacOverviewVo overview() {
        return rbacAdmin.overview();
    }

    @PutMapping("/users/{userId}/roles")
    public Map<String, Object> assignRoles(@PathVariable long userId, @AuthenticationPrincipal String operator, @Valid @RequestBody RoleAssignmentDto request) {
        return rbacAdmin.assignRoles(userId, operator, request.roleIds());
    }

    @PutMapping("/users/{userId}/assignment")
    public UserOrganizationRoleAssignmentVo assignOrganizationRoles(@PathVariable long userId,
        @AuthenticationPrincipal String operator, @Valid @RequestBody UserOrganizationRoleAssignmentDto request) {
        return rbacAdmin.assignOrganizationRoles(userId, operator, request);
    }

    @PutMapping("/roles/{roleId}/permissions")
    public Map<String, Object> assignPermissions(@PathVariable long roleId, @Valid @RequestBody PermissionAssignmentDto request) {
        return rbacAdmin.assignPermissions(roleId, request.permissionCodes());
    }
}
