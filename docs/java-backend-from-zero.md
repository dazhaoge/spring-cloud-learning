# 从零学习 Java 后端与 Spring Cloud

这份教程面向第一次接触 Java 的学习者。建议先按顺序运行项目，再逐章读代码、改一处、验证一处。文档以仓库当前源码为准；配置值只用于本机学习环境。

## 1. 先认清项目在做什么

浏览器把 HTTP 请求发给 Gateway，Gateway 根据路径转发到业务微服务。账号服务管理登录、用户和 RBAC；表单服务演示 MyBatis-Plus CRUD 与秒杀。两个服务通过 MySQL 保存业务数据，通过 Nacos 发现彼此；表单服务通过 OpenFeign 请求账号服务；Redis 用于秒杀库存闸门。

```text
浏览器 → Gateway :8081 → account-service :8082 → MySQL
                        → form-service    :8083 → MySQL
                                              ↘ Redis
                                  form-service → Nacos → account-service (OpenFeign)
```

本机在 IDEA 中运行 Java 服务时，连接地址为 `localhost`。在 Docker 容器之间连接时用 Compose 服务名，例如 `mysql`、`redis`、`nacos`。不要把这两种地址混用。

### 常见 Java 词汇

| 词汇 | 初学者理解 | 本项目示例 |
| --- | --- | --- |
| class / 类 | 描述一类数据或行为的代码文件 | `DemoForm` 表示一条表单记录 |
| object / 对象 | 类在运行时的一份具体数据 | `new DemoForm()` |
| method / 方法 | 类里的一个可执行操作 | `pageForms(...)` |
| interface / 接口 | 约定一组方法，由实现类完成 | `FormService` 约定业务能力 |
| dependency injection | Spring 创建并传入依赖对象 | Controller 构造函数收到 Service |
| annotation / 注解 | 写在代码上的元数据，供框架识别 | `@RestController`、`@Service` |
| exception / 异常 | 表示操作失败的控制流程 | 参数不合法、数据库连接失败 |

先阅读 `AccountServiceApplication.java`、`FormServiceApplication.java`、`GatewayServiceApplication.java` 的 `main` 方法。`SpringApplication.run(...)` 是每个服务的启动入口。

## 2. 安装和第一次启动

### 准备软件

- IntelliJ IDEA，打开 `backend/pom.xml` 作为 Maven 项目。
- JDK 17。IDEA 的 Project SDK 与 Maven Runner JDK 都设为 17。
- Docker Desktop。它提供本机 MySQL、Nacos、Redis 容器。
- HexHub 用来查看 MySQL；连接地址是 `127.0.0.1:3306`。

### 启动依赖

从项目根目录的 PowerShell 运行：

```powershell
docker compose --env-file backend/.env up -d mysql nacos redis
docker compose --env-file backend/.env ps
```

等待 MySQL 状态变为 `healthy`。使用 IDEA 的 Maven 面板刷新 Maven 项目依赖。项目中的默认本机连接参数为：MySQL 数据库 `learning_platform`、用户名 `learning`、密码 `learning_pass`；Redis `localhost:6379`；Nacos `localhost:8848`。不要把这些本机演示密码用于公网环境。

### 用 IDEA 启动微服务

先启动 `AccountServiceApplication`，再启动 `FormServiceApplication`，最后启动 `GatewayServiceApplication`。每个服务都应有单独的 Run 配置和 Run 控制台。启动时不使用 Dockerfile，也不要求先生成 JAR。若提示端口已占用，在 Run 窗口停止该服务已有实例后再启动。

健康检查：

```powershell
Invoke-RestMethod http://localhost:8082/actuator/health
Invoke-RestMethod http://localhost:8083/actuator/health
Invoke-RestMethod http://localhost:8081/actuator/health
```

健康状态都为 `UP` 后，从 `http://localhost:8081` 作为 API 入口。HexHub 新建 MySQL 连接：主机 `127.0.0.1`、端口 `3306`、数据库 `learning_platform`、用户 `learning`、密码 `learning_pass`。

### 启动失败先看哪里

1. IDEA Build 输出：Java 编译错误通常会指出文件名和行号。
2. Run 控制台最早出现的 `Caused by`：常见是端口冲突、MySQL 未启动、表不存在、Nacos/Redis 地址不对。
3. `docker compose --env-file backend/.env ps`：确认 MySQL、Nacos、Redis 仍在运行。
4. 用 `Get-NetTCPConnection -State Listen -LocalPort 8081,8082,8083,3306,6379,8848` 检查端口占用。
5. 不要只看最后一行异常；向上找到第一个根因。

## 3. 从请求理解分层和 DTO/VO

一次表单请求的调用顺序是：

```text
HTTP JSON → Controller → DTO 校验 → Service 业务规则 → Mapper → MySQL
HTTP JSON ← Controller ← VO 响应对象 ← Service  ← Entity ← MySQL
```

- **Controller**：理解 HTTP 路径、请求方式、认证/权限，把请求交给 Service。不要在这里堆 SQL 或业务规则。
- **DTO（Data Transfer Object）**：接口的输入数据结构，例如 `FormSaveDto`。它约束客户端可以提交哪些字段，并用 `@NotBlank` 等注解校验。
- **Entity**：数据库表的 Java 映射，例如 `DemoForm` 对应 `demo_form`。
- **Mapper**：数据访问层，例如 `DemoFormMapper extends BaseMapper<DemoForm>`。这里使用 MyBatis-Plus 操作表。
- **Service**：业务层，决定如何校验、转换、调用 Mapper，例如 `FormServiceImpl`。
- **VO（View Object）**：接口返回的数据结构，例如 `FormItemVo`。只返回客户端需要的字段，不把数据库 Entity 原样暴露出去。

命名建议：请求类型以 `Dto` 结尾，响应类型以 `Vo` 结尾；数据库对象以 `Entity` 概念理解。不要让 Controller 直接注入 Mapper 做业务，也不要把密码、内部字段放入 VO。

## 4. Java 与 Spring Boot 接口练习

先读 `backend/form-service/src/main/java/com/learning/cloud/controller/FormController.java`。`@RestController` 表示返回 JSON；`@RequestMapping` 定义路径前缀；`@GetMapping`、`@PostMapping`、`@PutMapping`、`@DeleteMapping` 分别对应 HTTP 操作。

本项目的接口形状：

| 用途 | 方法与路径 | 请求/响应 |
| --- | --- | --- |
| 分页查表单 | `GET /api/forms?page=1&size=10` | `PageVo<FormItemVo>` |
| 创建表单 | `POST /api/forms` | `FormSaveDto` |
| 修改表单 | `PUT /api/forms/{id}` | 路径 id + `FormSaveDto` |
| 删除表单 | `DELETE /api/forms/{id}` | 路径 id |

示例请求体：

```json
{"name":"我的第一条记录","description":"通过 IDEA 中的 Controller 调用链创建"}
```

`@Valid` 会触发 DTO 上的校验。校验写在 DTO 是为了让错误请求尽早失败；业务规则（例如用户只能修改自己的资料）应放在 Service 或安全边界中。

## 5. MyBatis-Plus 与数据库

先读：`entity/DemoForm.java`、`mapper/DemoFormMapper.java`、`service/impl/FormServiceImpl.java`。`BaseMapper` 提供常见 CRUD；`Wrappers.lambdaQuery()` 用方法引用指定列；`Page` 与 `PaginationInnerInterceptor` 提供分页。

`FormServiceImpl.pageForms` 的阅读方法：先看 page/size 如何限制范围，再看 keyword 是否为空，再看 `selectPage`，最后看 Entity 如何变成 VO。`createForm` 展示 DTO 到 Entity 的转换；`updateForm` 展示按 id 更新；`deleteForm` 展示按 id 删除。

新增一张业务表时，按顺序做：

1. 在 `backend/account-service/src/main/resources/schema.sql` 增加 `CREATE TABLE IF NOT EXISTS`。
2. 新建带 `@TableName` 的 Entity，并为主键加 `@TableId`。
3. 新建 `BaseMapper<Entity>` 接口；Mapper 包已由 `@MapperScan` 扫描。
4. 新建请求 DTO、响应 VO 和 Service 接口/实现。
5. Controller 注入 Service，映射 HTTP 请求，并设置认证与权限注解。
6. 用 Maven 编译，启动服务，请求接口，再在 HexHub 查询对应表。

初始化 SQL 文件不是业务层手写查询。它负责首次建表和演示数据；正常 CRUD 通过 MyBatis-Plus Mapper 完成。当前服务配置了启动时 schema 初始化，保留了数据库卷的数据，不要为改表而执行 `docker compose down -v`。

## 6. 登录、JWT、OAuth2 模拟和 RBAC

演示账号均为 `123456` 密码：`admin`、`vben`、`jack`。首次启动时 `AccountPasswordInitializer` 将初始密码用 BCrypt 哈希后写入 `demo_user.password_hash`；数据库不保存明文。入口为 `account-service/controller/AuthController.java`。这里的统一认证授权流程是教学用模拟，不是真正接入第三方身份提供商。

JWT 阅读顺序：

1. `AuthController.login`：接收登录请求并委托 `AccountAuthService`，通过后才签发令牌。
2. `AccountAuthServiceImpl`：从 Mapper 读取用户的密码哈希，用 `PasswordEncoder.matches(请求密码, 数据库哈希)` 校验。BCrypt 是单向哈希，不是可解密的加密；不能用 `==` 比较，也不应自行解密。
3. `AccountPasswordInitializer`：为已有但尚未设置哈希的学习账号生成 BCrypt 哈希；已设置哈希的账号不会在重启时被覆盖。首次演示密码为 `123456`。
4. `backend/common/.../JwtService.java`：签发和验签，关注 subject 和过期时间。
5. `account-service/security/JwtAuthFilter.java`：读取 `Authorization: Bearer ...`，验签后识别用户。
6. `RbacServiceImpl`：通过 Mapper 读取用户角色与权限码；`SecurityConfig` 和 Controller 的 `@PreAuthorize` 进一步检查接口权限。

RBAC 表关系为 `demo_user → sys_user_role → sys_role → sys_role_permission → sys_permission`。菜单可见性不是安全边界；服务端的 `@PreAuthorize` 才是最终授权检查。`admin` 管理 RBAC；普通账号不能靠浏览器改按钮来提升权限。

本地验证登录：

```powershell
$login = Invoke-RestMethod -Method Post http://localhost:8081/api/auth/login `
  -ContentType 'application/json' -Body '{"username":"admin","password":"123456"}'
$token = $login.data.accessToken
Invoke-RestMethod http://localhost:8081/api/users/me `
  -Headers @{ Authorization = "Bearer $token" }
```

先把 `$token` 理解为登录后的临时通行证。不要将密码放进 URL，也不要在日志中打印令牌。

## 7. Nacos、Gateway 和微服务调用

### Nacos

Nacos 提供服务注册发现和配置中心。账号、表单、Gateway 的 `application.yml` 中，`spring.application.name` 是服务名，Nacos discovery 的 `server-addr` 默认 `localhost:8848`。容器环境则传入 `nacos:8848`。

本项目的配置中心通过 `spring.config.import: optional:nacos:<service>.yaml` 导入远端配置。`optional` 表示没有远程配置时继续用本地 `application.yml`。新建 Nacos 配置时，Data ID 必须与服务导入的文件名一致，例如 `form-service.yaml`，Group 使用 `DEFAULT_GROUP`，内容为 YAML。不要把密码和 JWT 密钥写进 Git；真实环境应使用加密配置/Secret。

### Gateway

读 `backend/gateway-service/src/main/resources/application.yml`。`lb://account-service` 和 `lb://form-service` 中的 `lb` 表示通过注册中心按服务名负载均衡；Path 谓词决定哪些 URL 转到哪个服务。前端只调用 Gateway 的 8081，不直接依赖业务服务的端口。

新增 Controller 路径时，要检查 Gateway 是否有覆盖该路径的路由。验证先直连服务端口，再经 Gateway 验证，可快速区分路由错误和业务错误。

### OpenFeign

读 `backend/common/src/main/java/com/learning/cloud/client/AccountRbacClient.java`。接口上 `@FeignClient(name = "account-service")` 使用 Nacos 服务名；方法上的 `@GetMapping` 和 `@RequestParam` 描述远端 HTTP 合约。调用链是 `FormJwtAuthFilter → AccountRbacClient → account-service 内部接口`。

跨服务只传 API 合约所需的数据，不要把另一个服务的 Mapper/Entity 复制过来。当前共享数据库是为本机教学简化；正式微服务应由每个服务拥有自己的数据。

## 8. Redis 和秒杀

一般缓存示例与秒杀示例要区分：缓存允许过期后从数据库重建；秒杀库存是并发控制状态，不能用普通的“先读取再写入”实现。

本项目读码顺序：

1. `SeckillActivityInitializer` 用 `SET NX` 将活动 1001 初始库存设为 100，不覆盖已有库存。
2. `SeckillController` 从 Spring Security `Authentication` 读取用户名，不信任客户端传的 userId。
3. `SeckillServiceImpl` 执行 Redis Lua：检查活动、检查库存、检查用户是否重复，再原子预占库存。
4. MyBatis-Plus 插入 `PENDING` 订单，再由 RabbitMQ Publisher Confirm 确认消息已入持久化队列。
5. 消费者调用 `SeckillOrderProcessor`：先通过状态 CAS 抢占消费权，再在一个 MySQL 事务内条件扣减 `seckill_activity.stock` 并把订单改为 `SUCCEEDED`。
6. 若 MySQL 最终库存为 0，事务不扣库存，订单标记 `FAILED`；消费重试耗尽进入死信时同样失败并幂等回补 Redis 预占。
7. 数据库 `(activity_id, username)` 唯一索引是最终防重。已有数据库缺少订单 `status` 字段时，form-service 启动会检查并添加；活动库存表和 `operation_log` 表也会自动创建。

启动 Redis 后可用 `docker exec spring-learning-redis redis-cli GET seckill:activity:1001:stock` 查看库存。通过登录令牌请求：

```powershell
Invoke-RestMethod -Method Post http://localhost:8081/api/seckill/1001/orders `
  -Headers @{ Authorization = "Bearer $token" } -ContentType 'application/json' `
  -Body '{"activityId":1001}'
```

每个账号限一件，库存最多 100。前端学习路线 → 秒杀示例提供真实操作按钮，并轮询订单状态。页面分别展示 Redis 可用库存（含临时预占）和 MySQL 已确认成交后的库存。用 HexHub 执行 `SELECT stock FROM seckill_activity WHERE id=1001;` 查看最终库存。停止 RabbitMQ 再提交可验证生产端失败回补；消费端持续失败会走死信补偿。

Redis、MySQL 和 RabbitMQ 不能共享一个 ACID 事务。这里用 Saga 风格的“预占—确认—失败补偿”、订单状态 CAS 和幂等 Redis Lua 达到最终一致，而不是瞬时强一致。实际生产还要有 Outbox 发布器、库存对账、死信告警和人工补偿入口。

## 9. 消息队列、日志、部署

Compose 提供 RabbitMQ broker 和管理 UI：`http://localhost:15672`，账号 `learning`、密码 `learning_pass`。秒杀订单队列使用持久化队列、Publisher Confirm、消费重试、死信队列和 Jackson JSON 消息。死信补偿处理遇到数据库或 Redis 故障时会重新排队，避免吞掉库存回补任务。

日志章节关注请求关联 ID、MDC、脱敏和 JSON 日志。生产环境通常将应用日志写入 stdout，由容器平台采集；不要记录密码、JWT、内部 token。

部署章节的 Compose 可在本机运行已有依赖；服务 Dockerfile 需要拉取 Maven/Java 基础镜像，网络或镜像仓库不可用时会构建失败。在 IDEA 本机运行时，先启动 `mysql nacos redis rabbitmq redis-replica redis-sentinel-1 redis-sentinel-2 redis-sentinel-3`；本机 IDEA 默认 Redis 用 localhost，Compose profile 使用 Sentinel。Nginx 示例负责反向代理；Kubernetes 示例是 Deployment/Service 入门清单，真实环境还需要 Secret、探针、资源限制、Ingress、监控和持久化存储。

## 10. 推荐的练习路线

1. 不改代码，启动依赖与三个服务，确认健康检查。
2. 逐个打开 `controller → dto → service → mapper → entity → vo`，画出表单新增调用链。
3. 新增表单后在 HexHub 查询 `demo_form`，再用关键词和不同分页参数查询。
4. 用 `jack` 调用管理员 RBAC API，观察 403；用 `admin` 再试，观察权限差异。
5. 查看 Nacos 服务列表，确认三个服务注册；从 Gateway 调用表单 API。
6. 用同一账号两次参与秒杀，再用不同账号参与；对照 Redis 库存和 `seckill_order` 表。
7. 改一个 DTO 校验规则，在 IDEA Build/Run 中验证失败响应；完成后恢复或保留明确的业务规则。

每次只改一个点。先编译，再启动，再请求接口，最后查看数据库/Redis。遇到错误时记录命令、状态码、服务日志的首个根因和修复方法。
