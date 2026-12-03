# 课程目录与逐步验证清单

## 第 0 课：启动与边界
先启动 Docker Compose。HexHub 连 MySQL 的宿主机映射地址是 `127.0.0.1:3306`。理解 Compose 网络中 API 使用服务名 `mysql`，宿主机客户端使用 `127.0.0.1`。

## 第 1 课：分页 CRUD
阅读 `backend/form-service/src/main/java/com/learning/cloud/FormController.java`：分页上限、参数化 SQL、总数查询和 CRUD。每次接口改动后从网关发请求，再在 HexHub 查询 `demo_form` 验证落库。

## 第 2 课：认证
`AuthController` 包含教学用 HS256 JWT 生成，以及模拟 OAuth 授权确认、code 换 token。它不实现密码散列、刷新令牌、签名验证过滤器或真实 OAuth 客户端；把这些作为扩展练习，不能把演示端点用于真实认证。

## 第 3 课：用户、头像与菜单
`UserController` 从 `demo_user` 查询用户列表并更新个人资料；头像文件写入 `avatar_data` 命名卷，通过 `/uploads/avatars/...` 访问。`MenuController` 返回学习中心、用户管理和表单 CRUD 路由，Vben 以 backend 权限模式按服务端菜单生成路由。后续可补登录态验签与按角色过滤菜单。

## 第 4 课：Nacos 与服务拆分
Compose 启动独立的 `gateway-service`、`account-service`、`form-service`。三个服务通过 Nacos 注册发现；网关按路径路由，表单服务通过 OpenFeign 调用账号服务读取当前 RBAC 权限。Nacos 配置导入采用可选模式，未创建远程 Data ID 时仍使用各服务的本地默认配置。

## 第 5 课：MQ、日志与缓存
依次加消息生产/消费、可观测日志、Redis cache 与持久化，再加入主从和哨兵拓扑。Redis 单机 AOF 仅用于本机练习。

## 每阶段的人工验证
- `docker compose config --quiet` 验证 Compose 解析。
- `docker compose up -d --build` 构建并启动。
- `docker compose ps` 确认健康状态。
- 调用 `/api/forms` CRUD，HexHub 查询 `demo_form`。
- 调用 `/api/auth/login`、`/api/users/me`、`/api/menu/all` 检查接口响应。
- 前端执行 `pnpm install`、`pnpm --filter @vben/web-antd typecheck`、`pnpm --filter @vben/web-antd build`，随后浏览器走登录和业务流程。

