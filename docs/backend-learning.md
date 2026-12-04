# 后端示例索引

本文件索引当前可运行的后端代码。面向零基础的操作步骤、Java 词汇、启动方式、接口请求、排错顺序和练习题见 [`java-backend-from-zero.md`](java-backend-from-zero.md)。

## 一个请求怎么走

以创建表单为例：

1. `form-service/controller/FormController.java` 接收 `POST /api/forms`。
2. `dto/FormSaveDto.java` 描述并校验 HTTP 请求字段。
3. `service/FormService.java` 定义业务能力。
4. `service/impl/FormServiceImpl.java` 执行校验、DTO 到 Entity 转换和 MyBatis-Plus 调用。
5. `mapper/DemoFormMapper.java` 继承 `BaseMapper<DemoForm>` 操作数据库。
6. `entity/DemoForm.java` 映射数据库表。
7. `vo/FormItemVo.java` 定义返回给前端的字段。

## 接口速查

| 操作 | 方法 | 路径 | 关键源码 |
| --- | --- | --- | --- |
| 分页查询 | GET | `/api/forms?page=1&size=10&keyword=` | `FormController.page` |
| 新增 | POST | `/api/forms` | `FormController.create`、`FormServiceImpl.createForm` |
| 修改 | PUT | `/api/forms/{id}` | `FormController.update`、`FormServiceImpl.updateForm` |
| 删除 | DELETE | `/api/forms/{id}` | `FormController.delete`、`FormServiceImpl.deleteForm` |
| 登录 | POST | `/api/auth/login` | `AuthController.login`、`JwtService.issue` |
| 查询本人资料 | GET | `/api/users/me` | `UserController.me`、`UserProfileServiceImpl.findProfile` |
| 更新本人资料 | PUT | `/api/users/me` | `UserController.update`、`UserProfileServiceImpl.updateProfile` |
| 秒杀下单 | POST | `/api/seckill/1001/orders` | `SeckillController.participate`、`SeckillServiceImpl.participate` |
| 秒杀库存 | GET | `/api/seckill/1001` | `SeckillController.getActivity` |
| 我的秒杀订单状态 | GET | `/api/seckill/orders/{orderId}` | `SeckillController.getOrder` |
| 审计日志分页 | GET | `/api/logs?page=1&size=20` | `OperationLogController.page`、`OperationLogServiceImpl.page` |

所有浏览器 API 请求先进入 Gateway `localhost:8081`。微服务监听 8082/8083；本机 IDEA 运行时直接用 localhost。Docker 网络内使用服务名。

## 服务模块

- `account-service`：账号、JWT、用户、菜单、RBAC。控制器在 `controller/`，安全过滤器在 `security/`，业务服务在 `service/`，数据库访问在 `mapper/`。
- `form-service`：表单 CRUD、OpenFeign 客户端、秒杀、审计日志。秒杀链路为 `Controller → Redis Lua 预占 → MySQL PENDING → RabbitMQ → @Transactional 库存扣减+订单确认`；任一数据库更新失败事务回滚，失败进入死信并补偿 Redis。
- `gateway-service`：按 URL 路由到账号或表单服务。
- `common`：跨服务复用 JWT 工具。

## 注意

- `schema.sql` 用于建表与本地演示数据；不是 Controller 或 Service 中的业务 SQL。
- 本机默认演示账号密码统一为 `123456`；仅限本机练习。
- OAuth2 登录服务是模拟统一认证；RabbitMQ 秒杀消息有生产确认、消费重试和死信补偿。
- Redis 主从与 Sentinel 由 Compose 启动；IDEA 默认仍通过 `localhost:6379` 连接 Redis 主节点。跨 Redis/MySQL/MQ 是 Saga 最终一致，不是单个原子事务；生产还需 Outbox、库存对账、死信告警和故障演练。
