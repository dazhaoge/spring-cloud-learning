package com.learning.cloud.vo;

import java.util.List;

/** RBAC 管理页面需要的聚合响应；不向前端暴露数据库实体。 */
public record RbacOverviewVo(List<UserRoleVo> users, List<RolePermissionVo> roles,
    List<PermissionVo> permissions) {
  public record UserRoleVo(Long id, String username, String displayName, Long organizationId,
      String organizationName, Long departmentId, String departmentName, List<Long> roleIds) {}
  public record RolePermissionVo(Long id, String code, String name, List<String> permissionCodes) {}
  public record PermissionVo(String code, String name, String resource) {}
}
