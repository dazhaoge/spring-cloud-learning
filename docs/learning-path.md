# 初学者学习顺序

## 开始前

先读 [`java-backend-from-zero.md`](java-backend-from-zero.md) 的第 1、2 章：认识 Java 类、方法、Spring 注解，准备 JDK 17、IDEA、Docker Desktop 和 HexHub；再启动 MySQL、Nacos、Redis、RabbitMQ，以及 IDEA 中的 Gateway 和所需微服务。

## 课程顺序

1. **Java 接口与 DTO/VO 分层**：先从 Controller 开始，沿 Controller、DTO、Service、Mapper、Entity、VO 顺序追踪请求。
2. **MyBatis-Plus 与 CRUD**：创建、分页查询、更新、删除；使用 HexHub 验证数据库变化。
3. **登录与 RBAC**：JWT 过滤器、当前用户、角色权限和 401/403。
4. **Nacos**：注册服务、查看实例、创建远端 YAML 配置并理解本地回退。
5. **Gateway**：按路径路由，浏览器统一从 8081 访问。
6. **OpenFeign**：按 Nacos 服务名调用账号服务，处理跨服务超时和内部认证。
7. **Redis**：连接配置、key、TTL、持久化基础。
8. **电商秒杀全链路**：商品、购物车、Outbox、Redis 并发闸门、库存预留、订单状态机、复式支付和超时释放。
9. **消息、日志与部署**：理解 Publisher Confirm、消费 ACK、幂等、退避、DLQ、追踪 ID、Compose、Nginx、Kubernetes 入门。
10. **AI 对话与 RAG**：先读 [`ai-rag-stage-1.md`](ai-rag-stage-1.md) 建立 Dify/Gateway/SSE 基础，再读 [`ai-rag-stage-2.md`](ai-rag-stage-2.md) 学异步资料导入、RabbitMQ、来源去重、检索兜底、上下文窗口和微博保留策略。

## 每课学习循环

1. 在前端“后端学习路线”打开对应模块，先读学习步骤与概念。
2. 根据“源码位置”打开真实后端文件，按调用顺序从 Controller 读到 Mapper。
3. 对照配置示例，确认本机地址和容器地址区别。
4. 执行“验证”中的命令或请求，然后查看 IDEA Run 控制台、HexHub 或 Redis。
5. 完成练习，每次只改一个点；编译、重启服务、验证行为。

遇到启动或请求错误，记录服务名、端口、状态码和第一段 `Caused by`。排错流程见教程第 2 章。
