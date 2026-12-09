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
| 商品目录 | GET | `/api/store/products` | `product-service/ProductController.listActive` |
| 商品上架 | PATCH | `/api/store/products/{id}/publish` | `product-service/ProductCatalogService.setPublished` |
| 购物车 | GET/POST/PUT/DELETE | `/api/store/cart/**` | `cart-service/CartController`、`CartService` |
| 确认订单 | POST | `/api/store/orders` | `order-service/OrderCheckoutService.confirmCart`、`OrderWriteService` |
| 支付订单 | POST | `/api/store/payments/orders/{orderNo}` | `payment-service/PaymentService.pay`、支付 Outbox consumer |
| 审计日志分页 | GET | `/api/logs?page=1&size=20` | `OperationLogController.page`、`OperationLogServiceImpl.page` |

所有浏览器 API 请求先进入 Gateway `localhost:8081`。微服务监听 8082/8083；本机 IDEA 运行时直接用 localhost。Docker 网络内使用服务名。

## 服务模块

- `account-service`：账号、JWT、用户、菜单、RBAC。控制器在 `controller/`，安全过滤器在 `security/`，业务服务在 `service/`，数据库访问在 `mapper/`。
- `form-service`：表单 CRUD、审计日志，以及 Redis / ES / JVM 学习示例。
- `product-service`、`cart-service`、`inventory-service`、`order-service`、`payment-service`：独立商品、购物车、库存、订单和支付边界；订单/库存/支付状态与待发消息使用本地事务写 Outbox，再由 Relay 发布 RabbitMQ；消费者使用 eventId、状态 CAS 和业务唯一键幂等处理。完整时序和异常边界见 [`ecommerce-full-flow.md`](ecommerce-full-flow.md)。
- `gateway-service`：按 URL 路由到账号或表单服务。
- `common`：跨服务复用的 API 契约、分页数据类型和 JWT 工具。
- `common-web`：账号与表单 MVC 服务共享的响应包装和异常映射；Gateway 不依赖此模块。
- `mybatis-support`：依赖 MyBatis-Plus 的分页执行器，支持 Wrapper 和自定义 Mapper/XML 查询。

## 注意

- `schema.sql` 用于建表与本地演示数据；不是 Controller 或 Service 中的业务 SQL。
- 本机演示账号首次启动时使用 `123456` 初始化；数据库只保存 `demo_user.password_hash` 中的 BCrypt 哈希，登录使用 `PasswordEncoder.matches` 校验，不保存或比较明文密码。
- OAuth2 登录服务是模拟统一认证；RabbitMQ 可靠投递采用 Outbox、Publisher Confirm、消费幂等、重试与死信队列。
- Redis 主从与 Sentinel 由 Compose 启动；IDEA 默认仍通过 `localhost:6379` 连接 Redis 主节点。Redis 只限制库存事务并发，不是库存账本；跨服务通过 Saga 最终一致，不是单个原子事务。
