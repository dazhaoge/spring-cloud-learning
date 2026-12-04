# Spring Cloud 学习工程

按学习顺序构建的 Spring Cloud 实战课程，前端以 Vben Admin 官方 Vue 3 + TypeScript + Vite Monorepo 为基础，选择 Ant Design Vue 应用 `frontend/apps/web-antd`。

## 启动学习环境

前置：Docker Desktop、Git（可选）、Node 20+ 与 pnpm 10+（前端）。Docker Compose 会启动基础设施、网关和两个业务服务：

```powershell
docker compose up -d --build
```

API: `http://localhost:8081`。分页 CRUD：`GET /api/forms?page=1&size=10&keyword=`；新增 `POST /api/forms`；更新 `PUT /api/forms/{id}`；删除 `DELETE /api/forms/{id}`。JSON 示例：`{"name":"第一条示例","description":"分页 CRUD"}`。

IDEA 默认 Run Configuration 使用 `localhost:6379` 单机 Redis。想让 IDEA 连接 Sentinel，在 form-service Run Configuration 的 Active profiles 填 `sentinel-local`；Compose 容器内部使用 `sentinel` profile 与容器服务名连接。

HexHub 新建 MySQL 连接：MySQL、主机 `127.0.0.1`、端口 `3306`、用户名 `learning`、密码 `learning_pass`、数据库 `learning_platform`。Root 密码 `learning_root`。本地学习默认值，不要暴露到公网。Compose 使用命名卷保存数据；`docker compose down` 保留卷，`docker compose down -v` 会删除数据库数据。

Nacos 控制台：<http://localhost:8080/>；Redis 主节点暴露 `6379` 并开启 AOF，另有一个 replica 和三个 Sentinel。RabbitMQ 管理台：<http://localhost:15672/>，账号 `learning`，密码 `learning_pass`。在 IDEA 运行后端时启动依赖：

```powershell
docker compose up -d mysql nacos redis rabbitmq redis-replica redis-sentinel-1 redis-sentinel-2 redis-sentinel-3
```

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

左侧“后端学习路线”菜单由后端控制，包含认证与授权、Nacos、Gateway、OpenFeign、MySQL/DTO-VO 分层、Redis、秒杀、消息队列、日志、Nginx/Docker/Kubernetes。每个模块页提供概念、真实源码位置、验证步骤、常见错误和练习题。

零基础完整操作手册：[`docs/java-backend-from-zero.md`](docs/java-backend-from-zero.md)。课程顺序：[`docs/learning-path.md`](docs/learning-path.md)。接口与源码速查：[`docs/backend-learning.md`](docs/backend-learning.md)。

## 当前实现状态

当前实现包含：独立 Gateway、账号/RBAC 服务、表单服务；Nacos 注册发现；表单服务通过 OpenFeign 读取账号服务的实时权限；JWT 与模拟 OAuth2 登录、Vben 登录初始化、后端动态菜单、用户资料与头像、MySQL 分页 CRUD。秒杀页面可真实提交订单：Redis Lua 预占可用库存；RabbitMQ 消费时在同一 MySQL 事务中扣减最终活动库存并确认订单，失败回补 Redis 预占；另含管理员审计日志分页页面。Redis Compose 配置包含主从复制和三 Sentinel 自动故障转移。

秒杀示例展示 Redis、MySQL、RabbitMQ 之间基于状态 CAS 和幂等补偿的最终一致性。真实线上系统还需补充 Outbox/对账任务、死信告警、压测与故障演练；教学工程仍与生产部署有差距。

