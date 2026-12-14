package com.learning.cloud.config;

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
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 表结构由 schema.sql 初始化；这里用 MyBatis-Plus 幂等写入学习用的初始 RBAC 数据。 */
@Component
public class RbacDataInitializer implements ApplicationRunner {
  private final DemoUserMapper users;
  private final SysRoleMapper roles;
  private final SysPermissionMapper permissions;
  private final SysUserRoleMapper userRoles;
  private final SysRolePermissionMapper rolePermissions;

  public RbacDataInitializer(DemoUserMapper users, SysRoleMapper roles, SysPermissionMapper permissions,
      SysUserRoleMapper userRoles, SysRolePermissionMapper rolePermissions) {
    this.users = users;
    this.roles = roles;
    this.permissions = permissions;
    this.userRoles = userRoles;
    this.rolePermissions = rolePermissions;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    SysRole admin = findOrCreateRole("ADMIN", "系统管理员");
    SysRole user = findOrCreateRole("USER", "普通用户");
    List<SysPermission> allPermissions = List.of(
        ensurePermission("user:list", "查看用户列表", "用户"),
        ensurePermission("profile:read:self", "查看个人资料", "个人资料"),
        ensurePermission("profile:update:self", "编辑个人资料", "个人资料"),
        ensurePermission("profile:avatar:self", "上传个人头像", "个人资料"),
        ensurePermission("form:read", "查看表单", "表单"),
        ensurePermission("form:create", "新增表单", "表单"),
        ensurePermission("form:update", "编辑表单", "表单"),
        ensurePermission("form:delete", "删除表单", "表单"),
        ensurePermission("code:snippet", "管理个人代码记录", "代码练习台"),
        ensurePermission("ai:chat", "使用 AI 对话", "AI 对话"),
        ensurePermission("knowledge:read", "查看知识库与导入任务", "知识库"),
        ensurePermission("knowledge:import", "导入知识库资料", "知识库"),
        ensurePermission("knowledge:sync", "同步授权微博", "知识库"),
        ensurePermission("rbac:manage", "管理角色与权限", "权限管理"),
        ensurePermission("product:manage", "管理商品上架与下架", "商品管理"),
        ensurePermission("commerce:use", "使用电商示例", "电商业务"));

    ensureUserRole("admin", admin.getId());
    ensureUserRole("vben", user.getId());
    ensureUserRole("jack", user.getId());
    allPermissions.forEach(permission -> ensureRolePermission(admin.getId(), permission.getId()));
    for (String code : List.of("profile:read:self", "profile:update:self", "profile:avatar:self", "form:read", "code:snippet",
        "ai:chat", "knowledge:read", "knowledge:import", "commerce:use")) {
      allPermissions.stream().filter(permission -> code.equals(permission.getCode())).findFirst()
          .ifPresent(permission -> ensureRolePermission(user.getId(), permission.getId()));
    }
  }

  private SysRole findOrCreateRole(String code, String name) {
    SysRole role = roles.selectOne(Wrappers.<SysRole>lambdaQuery().eq(SysRole::getCode, code));
    if (role != null) return role;
    role = new SysRole();
    role.setCode(code);
    role.setName(name);
    roles.insert(role);
    return role;
  }

  private SysPermission ensurePermission(String code, String name, String resource) {
    SysPermission permission = permissions.selectOne(
        Wrappers.<SysPermission>lambdaQuery().eq(SysPermission::getCode, code));
    if (permission != null) return permission;
    permission = new SysPermission();
    permission.setCode(code);
    permission.setName(name);
    permission.setResource(resource);
    permissions.insert(permission);
    return permission;
  }

  private void ensureUserRole(String username, Long roleId) {
    DemoUser user = users.selectOne(Wrappers.<DemoUser>lambdaQuery().eq(DemoUser::getUsername, username));
    if (user == null) return;
    Long count = userRoles.selectCount(Wrappers.<SysUserRole>lambdaQuery()
        .eq(SysUserRole::getUserId, user.getId()).eq(SysUserRole::getRoleId, roleId));
    if (count == 0) {
      SysUserRole relation = new SysUserRole();
      relation.setUserId(user.getId());
      relation.setRoleId(roleId);
      userRoles.insert(relation);
    }
  }

  private void ensureRolePermission(Long roleId, Long permissionId) {
    Long count = rolePermissions.selectCount(Wrappers.<SysRolePermission>lambdaQuery()
        .eq(SysRolePermission::getRoleId, roleId).eq(SysRolePermission::getPermissionId, permissionId));
    if (count == 0) {
      SysRolePermission relation = new SysRolePermission();
      relation.setRoleId(roleId);
      relation.setPermissionId(permissionId);
      rolePermissions.insert(relation);
    }
  }
}
