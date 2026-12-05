export interface BackendLesson {
  title: string;
  summary: string;
  steps: string[];
  configTitle: string;
  config: string;
  codeTitle: string;
  code: string;
  extraTitle?: string;
  extraCode?: string;
  frontendTitle?: string;
  frontendCode?: string;
  showRbacFlow?: boolean;
  notes: string[];
}

export const backendLessons: Record<string, BackendLesson> = {
  rbac: {
    title: 'RBAC 角色权限控制',
    summary: 'RBAC 将用户分配给角色，再把权限分配给角色。后端从数据库加载权限并在每个请求验证；前端用同一权限码控制菜单和按钮显示。',
    steps: ['用户登录后拿到签名 JWT；后续请求通过 Authorization: Bearer 携带令牌。', 'JWT 过滤器验签后，从 MySQL 联表读取最新角色和权限，构造 Spring Security Authentication。', '后端用 @PreAuthorize 强制检查权限；前端只负责隐藏无权菜单和按钮，不能代替后端鉴权。', '管理员在权限管理页面把用户分配给角色、把权限码分配给角色；后端下一次请求即应用变更，前端重新拉取权限码后更新菜单和按钮。'],
    configTitle: 'RBAC 数据模型：用户—角色—权限多对多',
    config: `CREATE TABLE sys_role (\n  id BIGINT PRIMARY KEY AUTO_INCREMENT,\n  code VARCHAR(80) NOT NULL UNIQUE,\n  name VARCHAR(120) NOT NULL\n);\nCREATE TABLE sys_permission (\n  id BIGINT PRIMARY KEY AUTO_INCREMENT,\n  code VARCHAR(120) NOT NULL UNIQUE,\n  name VARCHAR(160) NOT NULL,\n  resource VARCHAR(160) NOT NULL\n);\nCREATE TABLE sys_user_role (\n  user_id BIGINT NOT NULL, role_id BIGINT NOT NULL,\n  PRIMARY KEY (user_id, role_id),\n  FOREIGN KEY (user_id) REFERENCES demo_user(id),\n  FOREIGN KEY (role_id) REFERENCES sys_role(id)\n);\nCREATE TABLE sys_role_permission (\n  role_id BIGINT NOT NULL, permission_id BIGINT NOT NULL,\n  PRIMARY KEY (role_id, permission_id),\n  FOREIGN KEY (role_id) REFERENCES sys_role(id),\n  FOREIGN KEY (permission_id) REFERENCES sys_permission(id)\n);`,
    codeTitle: 'JwtAuthFilter.java：验签并加载用户权限',
    code: `import jakarta.servlet.*;\nimport jakarta.servlet.http.*;\nimport org.springframework.security.authentication.*;\nimport org.springframework.security.core.authority.SimpleGrantedAuthority;\nimport org.springframework.security.core.context.SecurityContextHolder;\nimport org.springframework.security.web.authentication.WebAuthenticationDetailsSource;\nimport org.springframework.web.filter.OncePerRequestFilter;\n\n@Component\nclass JwtAuthFilter extends OncePerRequestFilter {\n  private final JwtService jwt;\n  private final RbacService rbac;\n\n  JwtAuthFilter(JwtService jwt, RbacService rbac) {\n    this.jwt = jwt;\n    this.rbac = rbac;\n  }\n\n  @Override\n  protected void doFilterInternal(HttpServletRequest request,\n      HttpServletResponse response, FilterChain chain)\n      throws ServletException, IOException {\n    String header = request.getHeader("Authorization");\n    if (header != null && header.startsWith("Bearer ")) {\n      String username = jwt.subject(header.substring(7));\n      if (username != null && rbac.userExists(username)) {\n        var authorities = rbac.authorities(username).stream()\n          .map(SimpleGrantedAuthority::new).toList();\n        var auth = new UsernamePasswordAuthenticationToken(\n          username, null, authorities);\n        SecurityContextHolder.getContext().setAuthentication(auth);\n      }\n    }\n    chain.doFilter(request, response);\n  }\n}`,
    extraTitle: 'SecurityConfig + 后端接口权限注解',
    extraCode: `import org.springframework.context.annotation.*;\nimport org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;\nimport org.springframework.security.config.annotation.web.builders.HttpSecurity;\nimport org.springframework.security.config.http.SessionCreationPolicy;\nimport org.springframework.security.web.*;\nimport org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;\n\n@Configuration\n@EnableMethodSecurity\nclass SecurityConfig {\n  @Bean\n  SecurityFilterChain api(HttpSecurity http, JwtAuthFilter jwt)\n      throws Exception {\n    return http.csrf(csrf -> csrf.disable())\n      .sessionManagement(s -> s.sessionCreationPolicy(\n        SessionCreationPolicy.STATELESS))\n      .authorizeHttpRequests(a -> a\n        .requestMatchers("/api/auth/login").permitAll()\n        .requestMatchers("/api/**").authenticated())\n      .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class)\n      .build();\n  }\n}\n\n@PreAuthorize("hasAuthority('form:delete')")\n@DeleteMapping("/{id}")\npublic boolean delete(@PathVariable long id) {\n  return formService.delete(id);\n}`,
    frontendTitle: 'Vue 页面：按权限控制操作按钮',
    frontendCode: `// script setup\nimport { computed } from 'vue';\nimport { useAccess } from '@vben/access';\nconst { hasAccessByCodes } = useAccess();\nconst canDelete = computed(() =>\n  hasAccessByCodes(['form:delete'])\n);\n\n// template：也可以使用 Vben 权限指令\n<button v-access:code="'form:delete'"\n  @click="removeRow(row.id)">删除</button>\n\n// 前端只负责展示；无权请求仍会由后端返回 403。`,
    showRbacFlow: true,
    notes: ['权限码使用稳定的资源:动作格式；表单权限为 form:read/create/update/delete。', 'admin 可管理 RBAC；vben 和 jack 是普通用户，只能读表单并维护自己的资料。', '真实源码位于 account-service/security、controller/RbacAdminController.java、service/impl/RbacServiceImpl.java；表单服务通过 Feign 从账号服务实时读取权限。', '演示密码仅用于本机；真实业务应存 BCrypt 哈希，并通过密钥管理服务保管 JWT 密钥。'],
  },
  auth: {
    title: 'JWT 登录与模拟 OAuth2',
    summary: '账号服务签发教学 JWT，过滤器在请求时验签；OAuth2 页面演示授权码步骤，但未连接真实身份提供商。',
    steps: ['先看 AuthController.login 如何签发 Token，再看 JwtAuthFilter 如何解析 Bearer Token。', '过滤器将用户名和 RBAC 权限放入 SecurityContext，SecurityConfig 要求 /api/** 登录。', 'Controller 上的 @PreAuthorize 进一步决定用户能否操作某项资源。'],
    configTitle: '本机 application.yml 中的演示密钥',
    config: `app:\n  jwt:\n    secret: \${APP_JWT_SECRET:local-learning-only-change-this-secret}\n\n# 本机通过环境变量覆盖；真实环境不要提交密钥`,
    codeTitle: '真实调用顺序：BCrypt 校验、登录签发、过滤器验签',
    code: `// AccountAuthServiceImpl：数据库保存 password_hash，不保存明文\nDemoUser user = users.selectOne(queryByUsername(username));\nboolean valid = user != null\n    && passwordEncoder.matches(rawPassword, user.getPasswordHash());\n\n// AuthController：密码正确后才签发 JWT\nif (!accountAuthService.authenticate(body.username(), body.password())) {\n  throw new ResponseStatusException(\n      HttpStatus.UNAUTHORIZED, "用户名或密码错误");\n}\nreturn new AuthTokenVo(jwtService.issue(body.username()),\n    "Bearer", 3600, "jwt");\n\n// JwtAuthFilter：后续请求验证 Authorization 头\nString header = request.getHeader("Authorization");\nif (header != null && header.startsWith("Bearer ")) {\n  String username = jwtService.subject(header.substring(7));\n  // 加载 RBAC 权限并写入 SecurityContext\n}`,
    notes: ['数据库仅存 demo_user.password_hash 的 BCrypt 哈希；matches 会验证密码，不会解密哈希。演示账号首次启动密码为 123456。', 'OAuth2 授权入口是本地 mock-consent，不是生产 OAuth2 服务。真实项目还需授权服务器、客户端注册、state/PKCE 与令牌轮换。'],
  },
  nacos: {
    title: 'Nacos 注册发现与配置中心',
    summary: '服务启动时注册实例，客户端按服务名发现地址；公共配置放入 Nacos，并在启动阶段导入。',
    steps: ['先运行 docker compose up -d nacos；宿主机打开 http://localhost:8080，容器内服务互访使用 nacos:8848。', '控制台新建配置时，Data ID 使用实际服务名，例如 form-service.yaml；Group 为 DEFAULT_GROUP，格式选 YAML。', '本地 application.yml 要保留 Nacos 地址与 spring.config.import；敏感信息由环境变量提供。'],
    configTitle: 'application.yml：注册服务并导入远程配置',
    config: `spring:\n  application:\n    name: account-service\n  cloud:\n    nacos:\n      discovery:\n        server-addr: \${NACOS_ADDR:localhost:8848}\n      config:\n        server-addr: \${NACOS_ADDR:localhost:8848}\n        file-extension: yaml\n\nspring.config.import: optional:nacos:account-service.yaml`,
    codeTitle: 'UserController.java：提供可被其他服务发现的接口',
    code: `@RestController\n@RequestMapping("/users")\nclass UserController {\n  @GetMapping("/{id}")\n  UserView getById(@PathVariable long id) {\n    return userService.getById(id);\n  }\n}`,
    notes: ['Nacos 地址必须先在本地 application.yml 或环境变量提供；远程配置不能负责定位它自己。容器内使用 nacos:8848，从 IDEA 运行时用 localhost:8848。', 'Data ID 要与 spring.config.import 名称相同；optional 表示远程配置不存在时继续使用本地配置。'],
  },
  gateway: {
    title: 'Spring Cloud Gateway 网关',
    summary: 'Gateway 作为统一 HTTP 入口，根据路径把流量转发到注册中心中的服务，并集中处理跨服务的过滤逻辑。',
    steps: ['网关模块使用 spring-cloud-starter-gateway 与 Nacos Discovery 依赖。', '路由通过 lb://服务名 使用 Nacos 注册发现；本地容器网络也要能访问注册中心。', '认证、请求 ID、限流等放在 GlobalFilter；业务校验仍应由后端服务负责。'],
    configTitle: 'application.yml：按服务名配置路由',
    config: `server:\n  port: 8081\nspring:\n  cloud:\n    gateway:\n      server:\n        webflux:\n          routes:\n            - id: account-service\n              uri: lb://account-service\n              predicates:\n                - Path=/api/auth/**,/api/user/**,/api/users/**,/api/menu/**,/api/menus/**,/api/admin/rbac/**,/uploads/**\n            - id: form-service\n              uri: lb://form-service\n              predicates:\n                - Path=/api/forms/**,/api/seckill/**`,
    codeTitle: 'TraceIdFilter.java：给请求补充追踪 ID',
    code: `@Component\nclass TraceIdFilter implements GlobalFilter, Ordered {\n  @Override\n  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {\n    String traceId = UUID.randomUUID().toString();\n    ServerWebExchange forwarded = exchange.mutate()\n      .request(exchange.getRequest().mutate()\n        .header("X-Trace-Id", traceId).build()).build();\n    return chain.filter(forwarded);\n  }\n  @Override public int getOrder() { return -1; }\n}`,
    notes: ['Gateway 基于 WebFlux，避免在过滤器中使用阻塞式 JDBC。', 'Cookie、Authorization 等敏感头需要明确转发策略，不要把所有请求头无差别记录到日志。'],
  },
  openfeign: {
    title: '服务调用与 OpenFeign',
    summary: '业务服务通过声明式客户端调用其他服务。OpenFeign 按服务名调用，Spring Cloud LoadBalancer 选择实例。',
    steps: ['把服务拆成独立 Spring Boot 模块；调用方只依赖对方定义的 API 契约。', '在启动类启用 Feign 扫描，并为客户端设置服务名和接口路径。', '配置连接/读取超时；重试和熔断应基于幂等性和业务容忍度启用。'],
    configTitle: 'application.yml：设置客户端超时',
    config: `spring:\n  cloud:\n    openfeign:\n      client:\n        config:\n          account-service:\n            connect-timeout: 3000\n            read-timeout: 3000\n            logger-level: basic`,
    codeTitle: '启动类与 Feign Client',
    code: `@SpringBootApplication\n@EnableFeignClients\nclass FormServiceApplication { }\n\n@FeignClient(name = "account-service")\ninterface AccountRbacClient {\n  @GetMapping("/internal/rbac/authorities")\n  List<String> authorities(\n      @RequestParam("username") String username,\n      @RequestHeader("X-Internal-Token") String internalToken);\n}\n\n// JwtAuthFilter 验签后调用客户端，加载实时角色和权限。`,
    notes: ['跨服务传递 trace ID、登录身份等上下文时使用明确的请求头策略。', '共享 DTO 可放入小型 API 契约模块；不要把所有服务代码和数据库实体都抽成一个大 common 模块。'],
  },
  mysql: {
    title: 'MySQL 与分页 CRUD 接口',
    summary: '本项目按 Controller、DTO、Service、Mapper、Entity、VO 分层；MyBatis-Plus Mapper 负责数据库 CRUD 和分页。',
    steps: ['请求对象与数据库实体分开，校验输入后再进入业务层。', '所有分页接口用 MybatisPageHelper 统一限制 page/size 并组装 items/total/totalPages；搜索条件仍放在 Wrapper 或 Mapper XML。', '事务放在 Service 的业务边界，异常统一转换为 API 响应。'],
    configTitle: 'application.yml：通过环境变量连接数据库',
    config: `spring:\n  datasource:\n    url: \${DB_URL:jdbc:mysql://localhost:3306/learning_platform}\n    username: \${DB_USERNAME:learning}\n    password: \${DB_PASSWORD:learning_pass}\n    hikari:\n      maximum-pool-size: 10`,
    codeTitle: 'MyBatis-Plus 实际分页代码',
    code: `LocalDate startDate = query.getStartDate();
LocalDate endDate = query.getEndDate();
if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
  throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "开始日期不能晚于结束日期");
}
LocalDateTime start = startDate == null ? null : startDate.atStartOfDay();
LocalDateTime endExclusive = endDate == null ? null : endDate.plusDays(1).atStartOfDay();

var conditions = Wrappers.<DemoForm>lambdaQuery()
  .like(!keyword.isBlank(), DemoForm::getName, keyword)
  .ge(start != null, DemoForm::getCreatedAt, start)
  .lt(endExclusive != null, DemoForm::getCreatedAt, endExclusive)
  .orderByDesc(DemoForm::getCreatedAt)
  .orderByDesc(DemoForm::getId);

return MybatisPageHelper.<DemoForm>select(
    PageQuery.of(query.getPage(), query.getSize()),
    page -> mapper.selectPage(page, conditions))
  .map(FormItemVo::from);`,
    notes: ['本仓库 /api/forms 使用 MybatisPageHelper 和 MyBatis-Plus Wrapper 查询名称与 created_at 时间范围；多表查询把 Page<VO> 传给自定义 Mapper/XML，也复用相同分页执行器。', 'demo_form.created_at 是查询字段，schema.sql 和启动迁移都维护 (deleted, created_at, id) 联合索引；现有数据库无需重建表。'],
  },
  redis: {
    title: 'Redis 缓存与高可用',
    summary: 'Redis 适用于缓存、短期状态和计数器。持久化、复制和哨兵分别解决数据恢复、读扩展/副本和故障转移。',
    steps: ['单机开发使用 AOF 持久化；生产按数据可恢复要求选择 AOF/RDB 策略并监控磁盘。', '主从复制本身不自动选主；Sentinel 监控主节点并在故障时完成主从切换。', '缓存要设计 TTL、穿透/击穿保护和失效策略；不要将 Redis 当作唯一业务数据库。'],
    configTitle: 'Spring Boot Redis 客户端配置',
    config: `spring:\n  data:\n    redis:\n      host: \${REDIS_HOST:localhost}\n      port: \${REDIS_PORT:6379}\n      password: \${REDIS_PASSWORD:}\n      timeout: 2s\n\n# redis.conf 常见持久化配置\nappendonly yes\nappendfsync everysec`,
    codeTitle: 'StringRedisTemplate 缓存示例',
    code: `@Service\nclass ProductCache {\n  private final StringRedisTemplate redis;\n  ProductCache(StringRedisTemplate redis) { this.redis = redis; }\n\n  void cacheName(long id, String name) {\n    redis.opsForValue().set("product:" + id, name, Duration.ofMinutes(10));\n  }\n\n  String findName(long id) {\n    return redis.opsForValue().get("product:" + id);\n  }\n}`,
    notes: ['Compose 启动 redis、一个 replica 和三个 Sentinel；form-service 在 Compose profile 下用 Sentinel 自动发现主节点。', '本机 IDEA 默认仍连 localhost:6379；主从复制是异步的，故障切换期间需考虑少量已确认写入丢失的风险。', '本地验证可执行 docker exec spring-learning-redis-sentinel-1 redis-cli -p 26379 SENTINEL get-master-addr-by-name seckill-master。'],
  },
  seckill: {
    title: 'Redis 高并发秒杀示例',
    summary: '可直接点击下方按钮真实下单：Redis Lua 原子预占库存，MySQL 记录订单，RabbitMQ 异步处理；失败订单通过死信队列释放预占库存。',
    steps: ['Compose 中 Redis 主从与 Sentinel 提供主节点自动发现；IDEA 默认连接本机 Redis，也可选择 sentinel-local。', '活动 1001 的 MySQL seckill_activity 是最终库存账本，初始 100 件；Redis 保存可用库存视图并且不覆盖已有预占。', 'Controller 从 Authentication 读取用户名，Lua 原子检查库存与一人一单并预占 Redis 可用库存。', '服务先写入 PENDING 订单，再以 RabbitMQ publisher confirm 确认消息进入持久化队列。', '消费者使用状态 CAS 防重复消费，再在同一 MySQL 事务内执行“活动库存减一 + 订单改 SUCCEEDED”；条件更新确保最终库存不会小于 0。', '如果 MySQL 已无库存，订单改 FAILED 且数据库不扣库存；消费重试耗尽进入死信后，幂等 Lua 释放 Redis 预占。'],
    configTitle: 'Compose 与 Spring Boot Redis 配置',
    config: `# application.yml：IDEA 默认使用 localhost:6379 单机 Redis\nspring:\n  data:\n    redis:\n      host: \${REDIS_HOST:localhost}\n      port: \${REDIS_PORT:6379}\n\n# IDEA Run Configuration → Active profiles 填 sentinel-local\n# application-sentinel-local.yml：\nspring.data.redis.sentinel:\n  master: seckill-master\n  nodes: localhost:26379, localhost:26380, localhost:26381\n\n# Docker Compose 内部 profile 使用容器 DNS 名 sentinel`,
    codeTitle: '临时预占与最终库存事务',
    code: `// Redis Lua：高并发下先预占可用库存\nredis.call('DECR', stockKey)\nredis.call('SADD', buyersKey, username)\n\n// MySQL 先记录 PENDING，RabbitMQ 持久化消息\nmapper.insert(order)\nrabbit.convertAndSend(EXCHANGE, ROUTING_KEY, event, correlationData)\n\n// SeckillOrderProcessor.confirmOrder 使用 @Transactional\nUPDATE seckill_order SET status='PROCESSING'\n WHERE id=? AND status='PENDING'; -- CAS 抢占消费权\nUPDATE seckill_activity SET stock=stock-1\n WHERE id=? AND stock>0; -- 影响行数为 1 才表示有库存\nUPDATE seckill_order SET status='SUCCEEDED'\n WHERE id=? AND status='PROCESSING';\n// 三条 SQL 同一事务，任一步异常都会回滚\n\n// DB 库存不足或死信：订单 FAILED，Redis Lua 幂等回补`,
    notes: ['Redis 可用库存是并发保护用的预占视图；MySQL seckill_activity.stock 是最终成交库存。MQ 消费将数据库扣库存和订单改成功放进同一事务，事务没提交就没有最终扣减。', 'Redis、MySQL、RabbitMQ 不能组成单一原子事务。示例用 Publisher Confirm、订单状态 CAS、重试、死信和 Redis 补偿实现最终一致；生产还要 Outbox、死信告警和库存对账。', '实现位置包括 SeckillController、SeckillServiceImpl、SeckillOrderProcessor、SeckillOrderConsumer、SeckillActivityMapper、RabbitMqConfig 和 Redis Lua。'],
  },
  mq: {
    title: '消息队列与异步处理',
    summary: '消息队列解耦生产者和消费者，适合异步任务、削峰和事件通知；消息可靠性需要生产端确认、持久化和幂等消费共同保证。',
    steps: ['定义稳定的事件契约，消息中包含业务 ID 与事件版本。', '使用确认机制、重试和死信队列处理发送失败与持续失败的消息。', '消费者按业务键实现幂等；跨数据库和 MQ 使用 Outbox 等方案避免双写不一致。'],
    configTitle: 'RabbitMQ 连接配置示例',
    config: `spring:\n  rabbitmq:\n    host: \${RABBITMQ_HOST:localhost}\n    port: \${RABBITMQ_PORT:5672}\n    username: \${RABBITMQ_USERNAME:learning}\n    password: \${RABBITMQ_PASSWORD:learning_pass}\n    publisher-confirm-type: correlated\n    publisher-returns: true`,
    codeTitle: '后端生产消息与消费消息',
    code: `@Component\nclass OrderEvents {\n  private final RabbitTemplate rabbit;\n  OrderEvents(RabbitTemplate rabbit) { this.rabbit = rabbit; }\n\n  void publishCreated(long orderId) {\n    rabbit.convertAndSend("order.events", "order.created",\n      new OrderCreated(orderId));\n  }\n\n  @RabbitListener(queues = "order.created.queue")\n  void onCreated(OrderCreated event) {\n    // 先检查 eventId 是否已处理，再执行业务\n    notificationService.sendOnce(event.orderId());\n  }\n}`,
    notes: ['Compose 会启动带管理页面的 RabbitMQ，地址 http://localhost:15672，账号 learning，密码 learning_pass。', '秒杀订单使用持久化队列、Publisher Confirm、消费重试、死信队列和 MySQL 状态幂等更新。'],
  },
  logging: {
    title: '日志、审计与链路追踪',
    summary: '使用结构化日志和统一关联 ID 串起 Gateway 与微服务调用；业务审计记录操作主体和结果，但避免写入密码、令牌等敏感信息。',
    steps: ['日志输出到 stdout，由容器平台采集；按环境配置级别和滚动策略。', 'MDC 放入 traceId，Feign 调用传递 trace header，日志平台按 traceId 检索。', '审计日志记录谁在何时对什么资源执行何操作以及结果，注意脱敏和访问控制。'],
    configTitle: 'logback-spring.xml：控制台结构化日志',
    config: `<configuration>\n  <appender name="JSON" class="ch.qos.logback.core.ConsoleAppender">\n    <encoder class="net.logstash.logback.encoder.LogstashEncoder">\n      <includeMdcKeyName>traceId</includeMdcKeyName>\n      <includeMdcKeyName>userId</includeMdcKeyName>\n    </encoder>\n  </appender>\n  <root level="INFO"><appender-ref ref="JSON" /></root>\n</configuration>`,
    codeTitle: '过滤器设置并清理 MDC',
    code: `try {\n  MDC.put("traceId", request.getHeader("X-Trace-Id"));\n  MDC.put("userId", currentUser.id());\n  filterChain.doFilter(request, response);\n} finally {\n  MDC.remove("traceId");\n  MDC.remove("userId");\n}`,
    notes: ['秒杀业务审计已写入 MySQL operation_log；下方分页页面通过 GET /api/logs 查询，仅 user:list 管理权限可访问。', 'IDEA Run 控制台仍输出服务运行日志；结构化集中采集、traceId 全链路追踪可继续作为扩展练习。'],
  },
  deploy: {
    title: 'Nginx、Docker 与 Kubernetes 部署',
    summary: '本地用 Docker Compose 编排开发依赖和服务；线上可用 Nginx 做边缘代理，再由 Kubernetes 管理容器副本和滚动更新。',
    steps: ['镜像只打包应用，密码等配置通过环境变量或 Secret 注入。', 'Kubernetes Deployment 管理副本和升级，Service 提供集群内稳定地址，ConfigMap 保存非敏感配置。', ' readinessProbe 确保应用就绪后接流量，requests/limits 控制资源使用。'],
    configTitle: 'Nginx 反向代理示例',
    config: `server {\n  listen 80;\n  location /api/ {\n    # 保留 /api/ 前缀，让 Gateway 根据 Path 谓词匹配路由\n    proxy_pass http://gateway:8081;\n    proxy_set_header Host $host;\n    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;\n    proxy_set_header X-Forwarded-Proto $scheme;\n  }\n}`,
    codeTitle: 'Kubernetes Deployment 与 Service',
    code: `apiVersion: apps/v1\nkind: Deployment\nmetadata:\n  name: account-service\nspec:\n  replicas: 2\n  selector:\n    matchLabels: { app: account-service }\n  template:\n    metadata:\n      labels: { app: account-service }\n    spec:\n      containers:\n        - name: app\n          image: learning/account-service:0.2.0\n          ports: [{ containerPort: 8082 }]\n          readinessProbe:\n            httpGet: { path: /actuator/health, port: 8082 }\n---\napiVersion: v1\nkind: Service\nmetadata: { name: account-service }\nspec:\n  selector: { app: account-service }\n  ports: [{ port: 8082, targetPort: 8082 }]`,
    notes: ['仓库 Compose 配置用于本机一键启动当前学习环境；Kubernetes 清单展示生产部署的基础对象，还需配套 Ingress、Secret、资源配额与监控。'],
  },
};

/** 每课对应真实源码、验证办法和练习；细节以仓库实现为准。 */
export interface BackendLessonGuide {
  files: string[];
  verify: string[];
  pitfalls: string[];
  exercises: string[];
}

export const backendLessonGuides: Record<string, BackendLessonGuide> = {
  rbac: {
    files: ['backend/account-service/src/main/java/com/learning/cloud/security/JwtAuthFilter.java', 'backend/account-service/src/main/java/com/learning/cloud/security/SecurityConfig.java', 'backend/account-service/src/main/java/com/learning/cloud/controller/RbacAdminController.java', 'backend/account-service/src/main/java/com/learning/cloud/service/impl/RbacServiceImpl.java', 'backend/account-service/src/main/resources/schema.sql'],
    verify: ['登录 admin，读取 /api/auth/codes。', '用 jack 请求一个管理员 API，观察 403；用 admin 再请求。', '在 HexHub 查看 sys_user_role 与 sys_role_permission 的关系。'],
    pitfalls: ['隐藏前端按钮不是授权；后端每个敏感接口仍要校验。', '检查权限码是否与 @PreAuthorize 字符串完全一致。'],
    exercises: ['给表单导出增加 form:export 权限，并确保普通用户请求返回 403。', '解释用户、角色、权限三张关系如何查到一个权限码。'],
  },
  auth: {
    files: ['backend/account-service/src/main/java/com/learning/cloud/controller/AuthController.java', 'backend/account-service/src/main/java/com/learning/cloud/service/impl/AccountAuthServiceImpl.java', 'backend/account-service/src/main/java/com/learning/cloud/config/AccountPasswordInitializer.java', 'backend/common/src/main/java/com/learning/cloud/JwtService.java', 'backend/account-service/src/main/java/com/learning/cloud/security/JwtAuthFilter.java', 'backend/account-service/src/main/resources/application.yml'],
    verify: ['POST /api/auth/login，body 用 {"username":"admin","password":"123456"}。', '把 data.accessToken 放进 Authorization: Bearer 请求 /api/users/me。', '用错误密码登录，预期 401。'],
    pitfalls: ['JWT 是签名令牌，不是加密的密码保险箱；不要把密码放进 Token。', '本项目 OAuth 流程是模拟授权，不是正式 OAuth2 身份服务。'],
    exercises: ['在 LoginDto 增加校验并观察错误输入的响应。', '追踪 JWT 从签发、请求头传递、过滤器验签到 SecurityContext 的路径。'],
  },
  nacos: {
    files: ['backend/account-service/src/main/resources/application.yml', 'backend/form-service/src/main/resources/application.yml', 'backend/gateway-service/src/main/resources/application.yml', 'compose.yaml'],
    verify: ['docker compose ps 确认 Nacos 运行，再打开 http://localhost:8080。', '查看服务列表中的 account-service、form-service、gateway-service。', '修改服务端口后重启，确认注册实例随之更新。'],
    pitfalls: ['IDEA 运行时用 localhost:8848；Docker 容器内用 nacos:8848。', '远程 Data ID 要与 spring.config.import 文件名相同，例如 form-service.yaml。'],
    exercises: ['在 Nacos 新建 form-service.yaml 放置一个非敏感开关，读取前后效果。', '停止 Nacos 后观察 optional 导入是否回退到本地配置。'],
  },
  gateway: {
    files: ['backend/gateway-service/src/main/resources/application.yml', 'backend/gateway-service/src/main/java/com/learning/cloud/GatewayServiceApplication.java', 'compose.yaml'],
    verify: ['通过 8081 调用登录和表单接口；再对照业务服务端口直连。', '确认 /api/forms 与 /api/seckill 路由到 form-service。', '观察 gateway 日志中的路由与服务发现错误。'],
    pitfalls: ['请求路径未匹配 Path 谓词会得到 404。', 'Gateway 使用 lb:// 服务名需要服务已注册到 Nacos。'],
    exercises: ['新增一个 /api/demo/** 路由并指向新服务名。', '解释浏览器只需要访问 Gateway 端口的原因。'],
  },
  openfeign: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/client/AccountRbacClient.java', 'backend/form-service/src/main/java/com/learning/cloud/security/FormJwtAuthFilter.java', 'backend/account-service/src/main/java/com/learning/cloud/controller/InternalRbacController.java', 'backend/form-service/src/main/java/com/learning/cloud/FormServiceApplication.java'],
    verify: ['从网关调用表单 API，检查 form-service 是否能从 account-service 读取当前权限。', '临时停止账号服务，观察 Feign 超时错误，再恢复服务。', '检查两个服务日志的请求路径和内部 token 校验。'],
    pitfalls: ['@FeignClient 的 name 是 Nacos 服务名，不是 localhost URL。', '内部服务调用也要鉴权；不能把内部 token 放进浏览器。'],
    exercises: ['增加一个只读内部接口并用 Feign 调用，定义清楚 DTO 返回类型。', '为 Feign 增加超时配置并说明超时与重试的区别。'],
  },
  mysql: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/controller/FormController.java', 'backend/form-service/src/main/java/com/learning/cloud/dto/FormSaveDto.java', 'backend/form-service/src/main/java/com/learning/cloud/service/impl/FormServiceImpl.java', 'backend/form-service/src/main/java/com/learning/cloud/mapper/DemoFormMapper.java', 'backend/form-service/src/main/java/com/learning/cloud/entity/DemoForm.java', 'backend/form-service/src/main/java/com/learning/cloud/vo/FormItemVo.java', 'backend/account-service/src/main/resources/schema.sql'],
    verify: ['POST /api/forms 新增一条记录，再在 HexHub 查询 demo_form。', 'GET /api/forms?page=1&size=5&keyword=第一条&startDate=2026-12-01&endDate=2026-12-31，检查时间范围和分页结果。', 'PUT 修改、DELETE 删除后重新查询确认结果。'],
    pitfalls: ['DTO 是请求格式，Entity 对应数据库，VO 是响应格式；不要混成一个万能对象。', '分页 size 有上限，避免一次读出全表。DDL 初始化脚本不是业务查询代码。'],
    exercises: ['添加一个状态字段并贯穿 schema、Entity、DTO、Service、VO。', '给列表增加状态筛选，并确保 SQL 条件仅在参数有值时生效。'],
  },
  redis: {
    files: ['backend/form-service/src/main/resources/application.yml', 'compose.yaml', 'backend/form-service/src/main/java/com/learning/cloud/config/SeckillActivityInitializer.java'],
    verify: ['docker exec spring-learning-redis redis-cli PING 应返回 PONG。', 'GET seckill:activity:1001:stock 查看初始化库存。', '重启 form-service 后再次 GET，确认已有库存不会被重置。'],
    pitfalls: ['Redis key 要有清晰前缀、生命周期和恢复策略。', 'AOF 有助于恢复 Redis 数据，但不能代替 MySQL 业务订单。'],
    exercises: ['用 Redis CLI 设置带 TTL 的临时 key，再观察过期。', '解释主从复制和 Sentinel 故障转移分别解决什么问题。'],
  },
  seckill: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/controller/SeckillController.java', 'backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillServiceImpl.java', 'backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillOrderProcessor.java', 'backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillOrderConsumer.java', 'backend/form-service/src/main/java/com/learning/cloud/mapper/SeckillActivityMapper.java', 'backend/form-service/src/main/java/com/learning/cloud/config/SeckillActivityInitializer.java', 'backend/account-service/src/main/resources/schema.sql'],
    verify: ['登录后点击“立即秒杀”：Redis 可用库存先预占，MySQL 成交库存暂时不变。', '订单变成 SUCCEEDED 后，seckill_activity.stock 减 1，订单状态与库存扣减同一事务提交。', '重复参与返回 DUPLICATE；活动售罄返回 SOLD_OUT；确认 MySQL 库存不会小于 0。', '测试投递或消费失败补偿，检查订单 FAILED、数据库库存不变、Redis 预占恢复。'],
    pitfalls: ['用户名从 Authentication 获取，不能接受客户端传入 userId。', '失败订单的 Redis 库存回补必须幂等；不能简单每次异常都 INCR。', 'Redis、MySQL、RabbitMQ 通过 Saga 最终一致，需给死信队列配置监控和库存对账。'],
    exercises: ['构造可重放的消费事件，验证同一 orderId 不会重复改变状态。', '扩展活动结束时间，并在 Lua 内校验活动状态和库存。'],
  },
  mq: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/config/RabbitMqConfig.java', 'backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillOrderConsumer.java', 'backend/form-service/src/main/resources/application.yml', 'compose.yaml'],
    verify: ['打开 http://localhost:15672 登录 learning / learning_pass 查看 learning.seckill.order 队列。', '前端提交秒杀后查看消息投递、消费者 ACK 和订单状态。', '停止消费者模拟异常，确认 3 次重试后消息进入 learning.seckill.order.dead。'],
    pitfalls: ['仅调用 convertAndSend 不等于消息已被消费。', '生产端确认、消费者 ACK、重试、死信和幂等是不同环节。'],
    exercises: ['定义带 eventId 的订单事件并说明重复消费如何避免重复业务。', '画出 Outbox 表、消息发布器和消费者之间的重试流程。'],
  },
  logging: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/controller/OperationLogController.java', 'backend/form-service/src/main/java/com/learning/cloud/service/impl/OperationLogServiceImpl.java', 'backend/form-service/src/main/java/com/learning/cloud/entity/OperationLog.java', 'frontend/apps/web-antd/src/views/learning/module.vue'],
    verify: ['完成一次秒杀，在当前页面的日志表格查询“秒杀下单”。', '翻页、按用户或操作关键词搜索并核对 total。', '使用无 user:list 权限的账号调用 GET /api/logs，确认返回 403。'],
    pitfalls: ['日志不能泄漏认证凭证。', 'traceId 需要跨 Gateway 和 Feign 传递，单服务生成不足以串链路。'],
    exercises: ['为秒杀失败增加结构化日志字段：activityId、原因、traceId。', '定义一条 RBAC 管理审计日志需要记录哪些字段。'],
  },
  deploy: {
    files: ['compose.yaml', 'backend/account-service/Dockerfile', 'backend/form-service/Dockerfile', 'backend/gateway-service/Dockerfile', 'README.md'],
    verify: ['先运行 docker compose config 检查 YAML，再启动基础设施。', '镜像构建前确认 Docker Desktop 正常且基础镜像可拉取。', '用健康检查与端口确认服务启动，不要只看容器处于 running。'],
    pitfalls: ['Compose 服务间连接用服务名；宿主机 IDEA 连接使用 localhost。', 'down -v 会删除命名卷数据库数据。', 'Dockerfile 构建需要访问 Maven 与基础镜像仓库。'],
    exercises: ['给服务添加 healthcheck 和 restart policy。', '为 Kubernetes Deployment 增加 requests/limits 与 Secret 环境变量。'],
  },
};

