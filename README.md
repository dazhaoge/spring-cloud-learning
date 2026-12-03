# Spring Cloud 学习工程

按学习顺序构建的 Spring Cloud 实战课程，前端以 Vben Admin 官方 Vue 3 + TypeScript + Vite Monorepo 为基础，选择 Ant Design Vue 应用 `frontend/apps/web-antd`。

## 启动学习环境

前置：Docker Desktop、Git（可选）、Node 20+ 与 pnpm 10+（前端）。Docker Compose 会启动基础设施、网关和两个业务服务：

```powershell
docker compose up -d --build
```

API: `http://localhost:8081`。分页 CRUD：`GET /api/forms?page=1&size=10&keyword=`；新增 `POST /api/forms`；更新 `PUT /api/forms/{id}`；删除 `DELETE /api/forms/{id}`。JSON 示例：`{"name":"第一条示例","description":"分页 CRUD"}`。

HexHub 新建 MySQL 连接：MySQL、主机 `127.0.0.1`、端口 `3306`、用户名 `learning`、密码 `learning_pass`、数据库 `learning_platform`。Root 密码 `learning_root`。本地学习默认值，不要暴露到公网。Compose 使用命名卷保存数据；`docker compose down` 保留卷，`docker compose down -v` 会删除数据库数据。

Nacos 控制台：<http://localhost:8080/>；Redis 暴露 `6379` 且启用 AOF。Compose 暂时以独立 Nacos、Redis 容器提供后续课程环境。

## 前端

从 `frontend/` 目录执行 `pnpm install`，再 `pnpm dev:antd` 启动 Ant Design 版本，默认地址 `http://localhost:5666`。构建使用 `pnpm --filter @vben/web-antd typecheck` 与 `pnpm --filter @vben/web-antd build`。官方模板源码和许可保留在仓库中。

登录页可切换 JWT 与“统一认证 OAuth2（模拟）”，演示账号 `admin / 123456`（默认）、`vben / 123456`、`jack / 123456`。登录后左侧“后端学习路线”菜单由 `/api/menu/all` 返回；课程页面讲解 Spring 配置、Java Controller/Filter/Feign 客户端和部署配置，不做前端请求接口演示。API 统一响应为 `{ code, data, message }`。

### 后端服务模块

| 模块 | 运行方式 | 职责 |
| --- | --- | --- |
| `backend/gateway-service` | 独立应用，8081 | Gateway 路由和唯一公开 API 入口 |
| `backend/account-service` | 独立应用，容器内 8082 | 登录、用户、菜单和 RBAC |
| `backend/form-service` | 独立应用，容器内 8083 | 表单 CRUD，通过 OpenFeign 查询账号权限 |
| `backend/common` | Maven 公共依赖 | JWT 签发与验签 |

Docker Compose 中仅映射 Gateway 的 8081；服务间调用使用 Nacos 注册名。账号和表单暂时共享 MySQL 实例与数据库以简化本机教学，业务表分开。

## RBAC 权限演示

后端以 `sys_user_role`、`sys_role_permission` 关系表实现用户—角色—权限模型。API 请求由 JWT 过滤器验签，并实时从数据库加载权限；Controller 使用 `@PreAuthorize` 拒绝未授权请求。管理员 `admin / 123456` 可以访问“功能示例 → RBAC 权限管理”，为演示用户分配角色并为角色分配权限。`vben` 和 `jack` 默认是表单只读普通用户：可查看课程和表单、编辑自己的资料；用户列表、表单写操作和 RBAC 管理仅管理员可用。后端在下一次请求时采用权限变更；前端重新拉取权限码后更新菜单和按钮。

本地 `APP_JWT_SECRET` 默认值仅用于开发学习。部署到其他环境前应设置独立的高熵密钥；本示例登录密码也仅用于本机演示。

## 课程路径

左侧“后端学习路线”菜单由后端控制，包含课程总览、认证与授权、Nacos 注册与配置、Gateway、OpenFeign、MySQL 分页 CRUD、Redis、消息队列、日志与链路追踪、Nginx/Docker/Kubernetes。每个模块页提供概念步骤、后端配置片段、Java 服务端代码和实践提示。实际运行的用户/表单 CRUD 页面保留在独立的“功能示例”菜单中。

## 当前实现状态

当前可运行：独立 Gateway、账号/RBAC 服务、表单服务；Nacos 注册发现；表单服务通过 OpenFeign 读取账号服务的实时权限；JWT 与模拟 OAuth2 登录、Vben 登录初始化、后端动态菜单、MySQL 用户列表/个人资料编辑、头像文件上传、MySQL 分页 CRUD。服务共同访问本地学习用的 MySQL 数据库，业务表分开。

后续课程继续加入 MQ、日志追踪、Redis 主从/哨兵、Nginx、Kubernetes，并把共享数据库进一步拆成服务独立的数据存储。后端容器基于 Java 17 构建，宿主机无需安装 Java。

