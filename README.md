# Spring Cloud 学习工程

按学习顺序构建的 Spring Cloud 实战课程，前端以 Vben Admin 官方 Vue 3 + TypeScript + Vite Monorepo 为基础，选择 Ant Design Vue 应用 `frontend/apps/web-antd`。

## 启动学习环境

前置：Docker Desktop、Git（可选）、Node 20+ 与 pnpm 11+（前端）。Docker Compose 全栈模式会启动基础设施、Gateway 和 account/form/AI/knowledge 四个业务服务：

```powershell
docker compose --env-file backend/.env up -d --build
```

全栈 Compose 模式与 IDEA Run 模式二选一。不要同时运行两套同名后端服务：它们会注册到同一 Nacos 默认分组，Gateway 可能轮询到另一套实例；Gateway 也会争用 8081 端口。若在 IDEA 中运行后端，只启动下方列出的基础依赖容器。

API: `http://localhost:8081`。分页 CRUD：`GET /api/forms?page=1&size=10&keyword=`；新增 `POST /api/forms`；更新 `PUT /api/forms/{id}`；删除 `DELETE /api/forms/{id}`。JSON 示例：`{"name":"第一条示例","description":"分页 CRUD"}`。

IDEA 默认 Run Configuration 使用 `localhost:6379` 单机 Redis。想让 IDEA 连接 Sentinel，在 form-service Run Configuration 的 Active profiles 填 `sentinel-local`；Compose 容器内部使用 `sentinel` profile 与容器服务名连接。

HexHub 新建 MySQL 连接：MySQL、主机 `127.0.0.1`、端口 `3306`、用户名 `learning`、密码 `learning_pass`、数据库 `learning_platform`。Root 密码 `learning_root`。本地学习默认值，不要暴露到公网。Compose 使用命名卷保存数据；`docker compose down` 保留卷，`docker compose down -v` 会删除数据库数据。

RBAC 组织/部门功能升级已有数据库时，按 [升级说明](docs/rbac-organization-department.md) 在 HexHub 执行一次 `backend/db/rbac-organization-department.sql`，再重启 account-service。

Nacos 控制台：<http://localhost:8080/>；Redis 主节点暴露 `6379` 并开启 AOF，另有一个 replica 和三个 Sentinel。RabbitMQ 管理台：<http://localhost:15672/>，账号 `learning`，密码 `learning_pass`。在 IDEA 运行后端时启动依赖：

```powershell
docker compose --env-file backend/.env up -d mysql nacos redis rabbitmq redis-replica redis-sentinel-1 redis-sentinel-2 redis-sentinel-3
```

## 前端

从 `frontend/` 目录执行 `pnpm install`，再 `pnpm dev:antd` 启动 Ant Design 版本，默认地址 `http://localhost:5666`。构建使用 `pnpm --filter @vben/web-antd typecheck` 与 `pnpm --filter @vben/web-antd build`。官方模板源码和许可保留在仓库中。

登录页可切换 JWT 与“统一认证 OAuth2（模拟）”，演示账号 `admin / 123456`（默认）、`vben / 123456`、`jack / 123456`。登录后左侧“后端学习路线”菜单由 `/api/menu/all` 返回；课程页面讲解 Spring 配置、Java Controller/Filter/Feign 客户端和部署配置，不做前端请求接口演示。API 统一响应为 `{ code, data, message }`。

### 后端服务模块

| 模块 | 运行方式 | 职责 |
| --- | --- | --- |
| `backend/gateway-service` | 独立应用，8081 | Gateway 路由和唯一公开 API 入口 |
| `backend/account-service` | 独立应用，8082 | 登录、用户、菜单和 RBAC |
| `backend/form-service` | 独立应用，容器内 8083 | 表单 CRUD、原有基础示例 |
| `backend/ai-service` | 独立应用，容器内 8084 | JWT 用户隔离的 AI 会话、SSE、分支和 Dify Chat API |
| `backend/knowledge-service` | 独立应用，容器内 8085 | 服务端代理 Dify Knowledge API 与数据集查询 |
| `backend/product-service` | IDEA 本地启动，8087 | 商品目录、展示、上下架和价格快照 |
| `backend/cart-service` | IDEA 本地启动，8088 | 用户购物车；结算时不信任购物车价格 |
| `backend/inventory-service` | IDEA 本地启动，8089 | MySQL 库存权威账本、预留/确认/释放、Redis Lua 并发闸门 |
| `backend/order-service` | IDEA 本地启动，8090 | 确认订单、状态机、Outbox、付款期限和超时取消 |
| `backend/payment-service` | IDEA 本地启动，8091 | 演示钱包、双分录支付账本和支付 Outbox |
| `backend/common` | Maven 公共依赖 | JWT 签发与验签 |

Docker Compose 当前仍只启动 Gateway 和原有基础业务服务；电商五个服务由 IDEA 启动。服务间调用使用 Nacos 注册名。电商各服务使用独立逻辑 schema（`learning_product` 等），本机可共用 MySQL 实例；HexHub 首次连接后以有建库权限的账号执行 `backend/db/commerce-databases.sql`。

## RBAC 权限演示

后端以 `sys_user_role`、`sys_role_permission` 关系表实现用户—角色—权限模型。API 请求由 JWT 过滤器验签，并实时从数据库加载权限；Controller 使用 `@PreAuthorize` 拒绝未授权请求。管理员 `admin / 123456` 可以访问“功能示例 → RBAC 权限管理”，为演示用户分配角色并为角色分配权限。`vben` 和 `jack` 默认是表单只读普通用户：可查看课程和表单、编辑自己的资料；用户列表、表单写操作和 RBAC 管理仅管理员可用。后端在下一次请求时采用权限变更；前端重新拉取权限码后更新菜单和按钮。

本地 `APP_JWT_SECRET` 默认值仅用于开发学习。部署到其他环境前应设置独立的高熵密钥；本示例登录密码也仅用于本机演示。

## 课程路径

左侧“后端学习路线”菜单由后端控制，菜单保持不变。“秒杀实战”页面现在是同一套电商全流程：商品上下架、商品展示、购物车、库存预留、确认订单、演示支付、订单超时取消和账本流水；“资金交易”页面查看支付服务双分录。每课提供概念、真实源码、文件路径、验证步骤、常见错误和练习题。整体架构说明见 [`docs/ecommerce-full-flow.md`](docs/ecommerce-full-flow.md)。

零基础完整操作手册：[`docs/java-backend-from-zero.md`](docs/java-backend-from-zero.md)。课程顺序：[`docs/learning-path.md`](docs/learning-path.md)。接口与源码速查：[`docs/backend-learning.md`](docs/backend-learning.md)。

## AI 对话与 RAG（阶段 1、2 已实现）

已新增 `ai-service` 与 `knowledge-service`，并通过 Gateway/Nacos 接入。前端“功能示例”下提供 AI 对话与知识库页面；JWT 认证复用现有登录。`ai-service` 持久化用户会话、消息和编辑分支，通过 SSE 代理 Dify Chat API，支持停止、继续、编辑后分支；每轮上下文按最近消息数和字符数限制。`knowledge-service` 支持文件/图片/Excel、网页清洗、授权微博内容导入，RabbitMQ 异步索引、来源去重、微博月度增量与 90 天清理；图片由 Dify 视觉 Chatflow 生成可检索描述。Dify 知识检索无命中时可选 Tavily 搜索兜底。先按 [`docs/ai-rag-stage-1.md`](docs/ai-rag-stage-1.md) 和 [`docs/ai-rag-stage-2.md`](docs/ai-rag-stage-2.md) 配置服务端密钥与数据集。

尚未配置 Dify/Tavily/授权微博密钥时，前端和服务可以启动，但对应外部功能无法端到端验证；图片识别需要 Dify Chatflow 启用视觉输入。当前上下文采用可配置的最近消息窗口并持久化每条回复的检索引用；长会话滚动摘要属于后续增强项。

## 当前实现状态

当前实现包含：独立 Gateway、账号/RBAC、表单、AI 与知识库服务；Nacos 注册发现；表单服务通过 OpenFeign 读取账号服务的实时权限；JWT 与模拟 OAuth2 登录、Vben 登录初始化、后端动态菜单、用户资料与头像、MySQL 分页 CRUD。秒杀页面可真实提交订单：Redis Lua 预占可用库存；RabbitMQ 消费时在同一 MySQL 事务中扣减最终活动库存并确认订单，失败回补 Redis 预占；另含管理员审计日志分页页面。交易教程加入了同库原子转账、唯一幂等键、双边流水、Outbox、RabbitMQ Confirm、幂等投影消费和死信队列；缓存页面可查看真实 Redis 命中、负缓存和互斥锁效果。Elasticsearch 单节点为 `search` 可选 Compose profile，不影响默认启动。

秒杀示例展示 Redis、MySQL、RabbitMQ 之间基于状态 CAS 和幂等补偿的最终一致性。真实线上系统还需补充 Outbox/对账任务、死信告警、压测与故障演练；教学工程仍与生产部署有差距。

资金转账的两边账户、两条 ledger 与 Outbox 事件在同一 MySQL 事务提交，余额不足则不扣款；用户可在学习页用相同幂等键重试，并观察 RabbitMQ 投影追赶主账。相关接口为 `GET /api/transactions/accounts`、`POST /api/transactions/transfers`（带 `Idempotency-Key`）和 `GET /api/transactions/accounts/{accountNo}/projection`。`account-service` 启动时会幂等执行 `schema.sql`；已有本地数据库启动账号服务即可补建钱包示例表，也可在 HexHub 手动执行该脚本。缓存接口是 `GET /api/cache-demo/forms/{id}`；ES 搜索/重建接口为 `GET /api/search-demo` 与 `POST /api/search-demo/reindex`。

需要学习 ES 时，在 `backend/.env` 设置 `ELASTICSEARCH_ENABLED=true`，再从仓库根目录执行：

```powershell
docker compose --env-file backend/.env --profile search up -d --build form-service elasticsearch
```

ES 仅用于本机开发/学习，容器关闭了认证；不要把它暴露到公网或照搬到生产环境。`form-service` 的 IDEA Run Configuration 需分别设置 `ELASTICSEARCH_ENABLED=true` 与 `ELASTICSEARCH_URL=http://localhost:9200`。

