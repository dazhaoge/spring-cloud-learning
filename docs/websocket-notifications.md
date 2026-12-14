# WebSocket 通知服务

## 事件路径

```text
订单状态事务
  └─ 同事务写 commerce_order_outbox
       └─ OrderOutboxRelay 发布 notification.push.v1
            └─ RabbitMQ 持久队列
                 └─ websocket-service 写 notification_inbox
                      ├─ MySQL：离线时仍可分页查询
                      └─ Redis Pub/Sub：通知所有 WebSocket 服务实例
                           └─ 当前用户的实时连接
```

业务服务不直接持有 WebSocket 连接，也不在数据库事务里同步调用通知服务。要发送通知的业务服务应在自己的本地事务中写 Outbox 事件，再由 Outbox Relay 发布到 `commerce.events`，路由键使用 `notification.push.v1`。这样业务数据提交和通知事件提交保持原子性；RabbitMQ 负责持久投递，通知服务按 `eventId` 幂等入库。

事件 JSON：

```json
{
  "eventId": "notification:唯一事件标识",
  "username": "接收人账号",
  "title": "通知标题",
  "message": "通知内容",
  "link": "/examples/commerce"
}
```

## 本机运行

后端服务使用 IntelliJ IDEA 的 Application Run 配置运行。新增 `websocket-service` 后，在 IDEA 重新加载 `backend/pom.xml`，运行 `WebSocketServiceApplication`，默认监听 `8086`。该服务需要本机可访问 MySQL、Redis、RabbitMQ、Nacos 和 `account-service`；JVM 参数及环境变量与其他服务保持一致，至少设置 `APP_JWT_SECRET`、`APP_INTERNAL_TOKEN`、数据库连接和 RabbitMQ 连接。

在 HexHub 中执行一次 `backend/db/commerce-databases.sql`，创建 `learning_notifications` 数据库并授权 `learning` 用户。服务启动时会通过 `schema.sql` 创建通知收件箱表。运行 `gateway-service` 后，浏览器统一访问 Gateway：

- REST：`/api/notifications/**`
- WebSocket：`/ws/notifications`

前端先用已登录 JWT 调用 `POST /api/notifications/ws-ticket` 获取 30 秒有效的一次性票据，再用票据建立 WebSocket 连接。JWT 不放进 WebSocket URL。断线后前端重新申请票据并连接；通知列表和已读、删除操作走 REST。

## 部署

Compose 的 `backend` profile 包含 `websocket-service`，Gateway 通过 Nacos 服务发现将 `/api/notifications/**` 和 `/ws/notifications/**` 路由给它。Nginx 对 `/ws/` 开启 HTTP/1.1 Upgrade。多实例部署时 MySQL 保存通知记录，Redis Pub/Sub 负责跨实例实时广播；客户端重连后从 MySQL 分页补取消息。
