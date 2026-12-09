# RBAC 组织、部门与人员关联

## 数据关系

```mermaid
erDiagram
  SYS_ORGANIZATION ||--o{ SYS_ORGANIZATION : parent
  SYS_ORGANIZATION ||--o{ SYS_DEPARTMENT : owns
  SYS_DEPARTMENT ||--o{ SYS_DEPARTMENT : parent
  SYS_ORGANIZATION ||--o{ DEMO_USER : assigns
  SYS_DEPARTMENT ||--o{ DEMO_USER : assigns
  DEMO_USER ||--o{ SYS_USER_ROLE : has
  SYS_ROLE ||--o{ SYS_USER_ROLE : assigned
```

每个人员最多绑定一个组织和一个部门，可绑定多个角色。部门必须属于所选组织。角色和权限仍沿用原有 `sys_user_role`、`sys_role_permission` 关联表；组织与部门通过 `demo_user.organization_id`、`demo_user.department_id` 归属。

## 现有 MySQL 数据库升级

全新数据库会由 `account-service/src/main/resources/schema.sql` 创建组织和部门表。现有持久化数据库不会因为 `CREATE TABLE IF NOT EXISTS` 自动增加用户表字段，需要在 HexHub 中选中 `learning_platform` 数据库，执行一次：

```text
backend/db/rbac-organization-department.sql
```

这个升级脚本会创建组织和部门表、给 `demo_user` 添加外键列，并把现有演示账号归到“学习示例组织 / 研发部”。脚本中的 `ALTER TABLE` 是一次性变更，不要重复执行。

## 后端调用流程

* `OrganizationDepartmentAdminController` 负责组织树、组织 CRUD、部门 CRUD 的 HTTP 路由，并要求 `rbac:manage`。
* `OrganizationDepartmentAdminServiceImpl` 负责组织树组装、上级归属校验、编码唯一性以及删除保护。
* `RbacAdminServiceImpl.assignOrganizationRoles` 在一个事务中更新人员组织、部门和角色；部门不属于所选组织、节点停用或操作者移除自己的 ADMIN 角色时会拒绝保存。
* `UserProfileServiceImpl` 在用户列表和个人资料响应中返回组织/部门名称。

## 页面和 API

后端菜单接口按 `rbac:manage` 动态返回“RBAC 权限管理”和“组织与部门”两个页面入口。组织/部门树使用 Ant Design Vue `Tree` 展示；人员页面用组织和部门字段配合多选角色。

| 用途 | 接口 |
| --- | --- |
| 查询混合组织/部门树 | `GET /api/admin/rbac/organization-tree` |
| 新增/编辑/删除组织 | `POST/PUT/DELETE /api/admin/rbac/organizations` |
| 新增/编辑/删除部门 | `POST/PUT/DELETE /api/admin/rbac/departments` |
| 一次保存人员的组织、部门、角色 | `PUT /api/admin/rbac/users/{userId}/assignment` |

删除接口采用保护性硬删除：如果节点还有下级或被人员引用，后端返回 400；先调整人员或下级节点，再删除上级。
