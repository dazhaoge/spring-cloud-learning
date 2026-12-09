# 电商全链路学习示例

这个示例沿用现有“秒杀实战”和“资金交易”学习菜单，不增加或改名后端学习路线菜单。两个页面分别讲完整购物订单流程与资金一致性专题；源码按业务边界放入独立 Spring Cloud 服务。

## 服务边界

| 服务 | 拥有的数据 | 负责的规则 |
| --- | --- | --- |
| product-service | 商品、商品状态、展示信息、价格版本 | 草稿、上架、下架、用户可见商品查询 |
| inventory-service | 可售、预占、已售库存和预占记录 | 条件预留、提交销售、释放库存、幂等和库存核对 |
| cart-service | 用户购物车行 | 加购、改数量、移除；购物车价格只作展示，不作为结算依据 |
| order-service | 订单、订单明细快照、活动结算锁、状态历史、Outbox | 结算、确认订单、支付期限、超时取消和 Saga 编排 |
| payment-service | 支付单、演示钱包、复式流水、支付 Outbox | 幂等扣款、商户入账、支付结果通知 |

五个服务使用独立逻辑 Schema（`learning_product`、`learning_inventory`、`learning_cart`、`learning_order`、`learning_payment`），本地可放在同一个 MySQL 实例；各服务只访问自己的库，跨服务数据只能通过 OpenFeign API 或 RabbitMQ 事件传递。生产部署再按容量和隔离要求拆分数据库实例，并为每个服务配置独立最小权限账号，禁止跨服务 JOIN 或共用 Mapper。首次使用在 HexHub 执行 `backend/db/commerce-databases.sql`。

## 下单、预占、支付、超时流程

```mermaid
sequenceDiagram
    actor User as 用户
    participant UI as 前端
    participant Cart as cart-service
    participant Product as product-service
    participant Order as order-service
    participant O1 as Order Outbox Relay
    participant MQ as RabbitMQ
    participant Stock as inventory-service
    participant Pay as payment-service
    participant P1 as Payment Outbox Relay

    User->>UI: 浏览上架商品 / 加入购物车
    UI->>Cart: 写入 productId + quantity
    User->>UI: 确认订单
    UI->>Order: 提交稳定 Idempotency-Key
    Order->>Cart: 读取当前用户购物车
    Order->>Product: 校验上架状态并取得可信价格
    Order->>Order: 唯一活动结算锁 + 本地事务写订单、价格快照和 Outbox
    O1->>MQ: 发布 ReserveInventory (Publisher Confirm)
    MQ->>Stock: 消费预占命令
    Stock->>Stock: 本地事务条件预占全部 SKU + 去重记录 + 结果 Outbox
    Stock->>MQ: 发布 InventoryReserved / InventoryRejected
    MQ->>Order: 幂等消费结果，状态进入 PENDING_PAYMENT 或 REJECTED
    Order->>Cart: 仅清除订单快照中未被修改的购物车行
    User->>UI: 选择支付
    UI->>Pay: POST 支付请求（幂等键）
    Pay->>Order: beginPayment，校验期限并 CAS 为 PAYMENT_PROCESSING
    Order->>Order: 同事务写 payment.requested Outbox
    O1->>MQ: Publisher Confirm 发布支付请求
    MQ->>Pay: 幂等支付消费者处理命令
    Pay->>Pay: 本地事务扣买家钱包、入商户钱包、写双边流水和结果 Outbox
    P1->>MQ: Publisher Confirm 发布 PaymentSucceeded
    MQ->>Order: 幂等消费，状态改 PAID 并写库存确认 Outbox
    Order->>MQ: InventoryCommit
    MQ->>Stock: 预占转已售

    Note over Stock: Redis Lua Sorted Set 并发闸门跨实例限制库存事务数；MySQL 仍是库存权威账本
    Note over Order: 到期扫描只取消 PENDING_PAYMENT；PAYMENT_PROCESSING 不会被超时任务误取消
    Order->>MQ: 超时取消事务同时写 InventoryRelease Outbox
    MQ->>Stock: 幂等释放预占库存
```

## 为什么选择本地事务 + Outbox + Saga

1. 同一个服务内的状态变更用数据库本地事务保证原子性，例如订单状态和订单 Outbox 一起提交、扣款与借贷流水一起提交。
2. 服务之间不假设一个 `@Transactional` 可以覆盖 MySQL、Redis 和 RabbitMQ。Outbox Relay 在 broker confirm 后标记事件已发布，消费者用 eventId/业务键唯一约束去重；消息是至少一次，不宣称 exactly-once。
3. 订单服务编排预占、付款、确认销售和取消补偿。每个命令可重试，状态转换用带旧状态的条件更新，所有命令都可重复接收。
4. 资金不做“删除交易”式回滚。退款通过新的反向复式流水表示；原支付记录保留，便于审计与对账。
5. 订单确认后价格、商品名、SKU 和数量写入订单明细快照。之后商品改名或调价，不改变历史订单金额。
6. 结算时再次校验商品仍上架与价格版本，购物车中的价格仅供浏览，不能由客户端指定金额。

## 状态与失败边界

- 订单：`PENDING_INVENTORY -> PENDING_PAYMENT -> PAYMENT_PROCESSING -> PAID`；库存拒绝为 `REJECTED`；未付款超时为 `CANCELLED`。
- 库存预留：按 `orderId + productId` 唯一；多 SKU 在库存服务的一个本地事务全部预占或全部回滚。
- 支付：每个订单只接受一个有效支付单。扣款、商户入账、两条不可变账务分录和支付 Outbox 同事务提交。
- 超时与支付竞争：`beginPayment` 与过期取消都对订单状态做数据库条件更新。只有 `PENDING_PAYMENT` 可以开始付款或取消，其中一个先成功；付款进入 `PAYMENT_PROCESSING` 后取消任务不能释放库存。
- 重复点击：前端复用同一个 Idempotency-Key；服务端唯一索引保证重复下单、扣款、退款和消费不会重复产生资金或库存效果。
- 活动结算：订单库为每个用户维护一条唯一活动结算锁，避免库存异步预留期间因购物车尚未清空而创建第二张订单；支付、拒绝或取消后释放锁。购物车行带随机版本标识，清理事件只删除下单时未发生变化的行，保留下单后新加/修改的商品。
- 故障恢复：Outbox 扫描未发送事件；消费者有限退避重试后进入持久 DLQ 并告警；Redis 并发闸门使用短期租约，异常退出后清理过期令牌；对账比较库存预占、订单状态、支付流水和余额快照。PAYMENT_PROCESSING 命令若进入 DLQ，需要核对订单和支付记录，再安全重放。

## 方案取舍

- 同步调用库存并立即创建订单：实现简单、反馈快，但并发尖峰直接压向库存数据库；适合低流量或可接受同步延迟的场景。
- Redis Lua 预扣后立即向用户返回“购买成功”：吞吐高，但 Redis 不是持久订单账本，数据库/MQ 故障会让承诺与成交不一致；本示例只把 Redis 当入口限流和预占层，最终以库存服务数据库确认。
- 本示例的 Redis 并发闸门 + 数据库预留 + Outbox + RabbitMQ：允许短暂处理中，通过跨实例闸门控制库存事务并发、队列削峰，具备重放和补偿能力；代价是异步状态、更多监控和对账工作。Redis 闸门不减少库存数量、不作为库存事实。
- XA 两阶段提交：需要参与方和协调器支持，跨网络资源长时间持锁且故障恢复复杂；外部支付通道通常不参与，故此电商流程采用本地事务和 Saga。
- 直接更新余额再发送 MQ：存在提交后进程退出导致漏消息的双写窗口；关键事件必须和本地业务状态一起写入 Outbox。
- 全局分布式锁：无法替代条件更新、唯一约束、数据库事务和补偿；热点库存使用原子预留、订单幂等与数据库最终判定。

## 生产边界

支付使用本地演示钱包，不连接真实支付机构。真实接入应通过支付渠道适配器，校验签名、金额、商户订单号、时间戳和回调重放，并实现退款冲正、渠道对账、密钥轮换及合规审计。当前 Compose 使用单节点 RabbitMQ / Redis / MySQL 仅供本地学习；生产需配置高可用、队列容量上限、告警、备份和灾备并按目标 SLA 演练。
