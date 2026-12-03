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
import com.learning.cloud.service.RbacAdminService;
import com.learning.cloud.service.RbacService;
import com.learning.cloud.vo.RbacOverviewVo;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** RBAC 业务规则集中在 Service；Controller 不直接读写表。 */
@Service
public class RbacAdminServiceImpl implements RbacAdminService {
  private final DemoUserMapper users;
  private final SysRoleMapper roles;
  private final SysPermissionMapper permissions;
  private final SysUserRoleMapper userRoles;
  private final SysRolePermissionMapper rolePermissions;
  private final RbacService rbac;

  public RbacAdminServiceImpl(DemoUserMapper users, SysRoleMapper roles, SysPermissionMapper permissions,
      SysUserRoleMapper userRoles, SysRolePermissionMapper rolePermissions, RbacService rbac) {
    this.users = users;
    this.roles = roles;
    this.permissions = permissions;
    this.userRoles = userRoles;
    this.rolePermissions = rolePermissions;
    this.rbac = rbac;
  }

  @Override
  public RbacOverviewVo overview() {
    List<SysUserRole> userRoleRows = userRoles.selectList(null);
    List<SysRolePermission> rolePermissionRows = rolePermissions.selectList(null);
    Map<Long, List<Long>> roleIdsByUser = userRoleRows.stream().collect(Collectors.groupingBy(
        SysUserRole::getUserId, Collectors.mapping(SysUserRole::getRoleId, Collectors.toList())));
    Map<Long, SysPermission> permissionById = permissions.selectList(null).stream()
        .collect(Collectors.toMap(SysPermission::getId, Function.identity()));
    Map<Long, List<String>> permissionCodesByRole = rolePermissionRows.stream().collect(Collectors.groupingBy(
        SysRolePermission::getRoleId,
        Collectors.mapping(row -> permissionById.get(row.getPermissionId()).getCode(), Collectors.toList())));

    var userViews = users.selectList(Wrappers.<DemoUser>lambdaQuery().orderByAsc(DemoUser::getId)).stream()
        .map(user -> new RbacOverviewVo.UserRoleVo(user.getId(), user.getUsername(), user.getDisplayName(),
            roleIdsByUser.getOrDefault(user.getId(), List.of()).stream().distinct().sorted().toList()))
        .toList();
    var roleViews = roles.selectList(Wrappers.<SysRole>lambdaQuery().orderByAsc(SysRole::getId)).stream()
        .map(role -> new RbacOverviewVo.RolePermissionVo(role.getId(), role.getCode(), role.getName(),
            permissionCodesByRole.getOrDefault(role.getId(), List.of()).stream().distinct().sorted().toList()))
        .toList();
    var permissionViews = permissions.selectList(Wrappers.<SysPermission>lambdaQuery()
            .orderByAsc(SysPermission::getResource).orderByAsc(SysPermission::getCode))
        .stream().map(permission -> new RbacOverviewVo.PermissionVo(
            permission.getCode(), permission.getName(), permission.getResource())).toList();
    return new RbacOverviewVo(userViews, roleViews, permissionViews);
  }

  @Override
  @Transactional
  public Map<String, Object> assignRoles(long userId, String operator, List<Long> requestedRoleIds) {
    if (users.selectById(userId) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
    List<Long> roleIds = requestedRoleIds == null ? List.of() : requestedRoleIds.stream().distinct().toList();
    List<SysRole> foundRoles = roleIds.isEmpty() ? List.of() : roles.selectBatchIds(roleIds);
    if (foundRoles.size() != roleIds.size()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "角色不存在");
    boolean keepsAdmin = foundRoles.stream().anyMatch(role -> "ADMIN".equals(role.getCode()));
    if (userId == rbac.userId(operator) && !keepsAdmin) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能移除当前操作者自己的管理员角色");
    }

    userRoles.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId));
    for (Long roleId : roleIds) {
      SysUserRole relation = new SysUserRole();
      relation.setUserId(userId);
      relation.setRoleId(roleId);
      userRoles.insert(relation);
    }
    return Map.of("userId", userId, "roleIds", roleIds);
  }

  @Override
  @Transactional
  public Map<String, Object> assignPermissions(long roleId, List<String> requestedCodes) {
    SysRole role = roles.selectById(roleId);
    if (role == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "角色不存在");
    List<String> codes = requestedCodes == null ? List.of() : requestedCodes.stream().distinct().toList();
    List<SysPermission> found = codes.isEmpty() ? List.of() : permissions.selectList(
        Wrappers.<SysPermission>lambdaQuery().in(SysPermission::getCode, codes));
    Set<String> foundCodes = found.stream().map(SysPermission::getCode).collect(Collectors.toSet());
    if (foundCodes.size() != codes.size()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "权限码不存在");
    if ("ADMIN".equals(role.getCode()) && !codes.contains("rbac:manage")) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ADMIN 角色必须保留 RBAC 管理权限");
    }

    rolePermissions.delete(Wrappers.<SysRolePermission>lambdaQuery().eq(SysRolePermission::getRoleId, roleId));
    for (SysPermission permission : found) {
      SysRolePermission relation = new SysRolePermission();
      relation.setRoleId(roleId);
      relation.setPermissionId(permission.getId());
      rolePermissions.insert(relation);
    }
    return Map.of("roleId", roleId, "permissionCodes", codes);
  }
}
