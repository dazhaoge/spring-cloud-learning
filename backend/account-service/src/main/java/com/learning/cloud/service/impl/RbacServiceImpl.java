package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.entity.SysPermission;
import com.learning.cloud.entity.SysRole;
import com.learning.cloud.entity.SysRolePermission;
import com.learning.cloud.entity.SysUserRole;
import com.learning.cloud.mapper.DemoUserMapper;
import com.learning.cloud.mapper.SysPermissionMapper;
import com.learning.cloud.mapper.SysRoleMapper;
import com.learning.cloud.mapper.SysRolePermissionMapper;
import com.learning.cloud.mapper.SysUserRoleMapper;
import com.learning.cloud.service.RbacService;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/** 通过 MyBatis-Plus Mapper 获取当前用户的实时角色和权限。 */
@Service
public class RbacServiceImpl implements RbacService {
  private final DemoUserMapper users;
  private final SysRoleMapper roles;
  private final SysPermissionMapper permissions;
  private final SysUserRoleMapper userRoles;
  private final SysRolePermissionMapper rolePermissions;

  public RbacServiceImpl(DemoUserMapper users, SysRoleMapper roles, SysPermissionMapper permissions,
      SysUserRoleMapper userRoles, SysRolePermissionMapper rolePermissions) {
    this.users = users;
    this.roles = roles;
    this.permissions = permissions;
    this.userRoles = userRoles;
    this.rolePermissions = rolePermissions;
  }

  @Override
  public boolean userExists(String username) {
    return users.selectCount(Wrappers.<DemoUser>lambdaQuery().eq(DemoUser::getUsername, username)) > 0;
  }

  @Override
  public List<String> roles(String username) {
    DemoUser user = userByUsername(username);
    if (user == null) return List.of();
    List<Long> ids = userRoles.selectList(Wrappers.<SysUserRole>lambdaQuery()
            .eq(SysUserRole::getUserId, user.getId()))
        .stream().map(SysUserRole::getRoleId).distinct().toList();
    if (ids.isEmpty()) return List.of();
    return roles.selectBatchIds(ids).stream().map(SysRole::getCode).sorted().toList();
  }

  @Override
  public List<String> permissions(String username) {
    DemoUser user = userByUsername(username);
    if (user == null) return List.of();
    List<Long> roleIds = userRoles.selectList(Wrappers.<SysUserRole>lambdaQuery()
            .eq(SysUserRole::getUserId, user.getId()))
        .stream().map(SysUserRole::getRoleId).distinct().toList();
    if (roleIds.isEmpty()) return List.of();
    List<Long> permissionIds = rolePermissions.selectList(Wrappers.<SysRolePermission>lambdaQuery()
            .in(SysRolePermission::getRoleId, roleIds))
        .stream().map(SysRolePermission::getPermissionId).distinct().toList();
    if (permissionIds.isEmpty()) return List.of();
    return permissions.selectBatchIds(permissionIds).stream().map(SysPermission::getCode).sorted().toList();
  }

  @Override
  public List<String> authorities(String username) {
    return java.util.stream.Stream.concat(roles(username).stream().map(role -> "ROLE_" + role),
        permissions(username).stream()).toList();
  }

  @Override
  public long userId(String username) {
    DemoUser user = userByUsername(username);
    if (user == null) throw new AccessDeniedException("用户不存在");
    return user.getId();
  }

  @Override
  public DemoUser userByUsername(String username) {
    return users.selectOne(Wrappers.<DemoUser>lambdaQuery().eq(DemoUser::getUsername, username));
  }

  @Override
  public Map<String, Object> userInfo(String username) {
    DemoUser user = userByUsername(username);
    if (user == null) throw new AccessDeniedException("用户不存在");
    return Map.of("id", user.getId(), "username", user.getUsername(), "realName", user.getDisplayName(),
        "email", user.getEmail(), "avatar", user.getAvatar(), "roles", roles(username),
        "permissions", permissions(username), "homePath", "/learning/overview");
  }
}
