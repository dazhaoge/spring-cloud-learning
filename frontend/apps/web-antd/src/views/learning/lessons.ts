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
    notes: ['权限码使用稳定的资源:动作格式；用户列表可用 user:list，表单可用 form:read/create/update/delete。', '当前项目管理员账号 admin 可管理 RBAC；vben 和 jack 是普通用户，只能读表单并维护自己的资料。', '账号服务实现位于 backend/account-service/src/main/java/com/learning/cloud/JwtAuthFilter.java、SecurityConfig.java、RbacService.java、RbacAdminController.java；表单服务从账号服务实时加载权限。', '教学工程保留本地演示密码；真实业务应将 BCrypt 密码哈希存入用户表，并使用密钥管理服务保管 JWT 密钥。'],
  },
  auth: {
    title: '认证与授权',
    summary: '在 Spring Security 中配置资源服务器，让 Gateway 或业务服务验证访问令牌，并用角色控制接口权限。',
    steps: ['认证确认调用者身份，授权决定调用者可以访问什么。', 'JWT 适合服务本地验签；OAuth2 适合统一认证中心签发令牌、多个服务共同验证。', '生产环境使用短期 access token、密钥轮换、HTTPS 和最小权限。'],
    configTitle: 'application.yml：启用 JWT 资源服务器',
    config: `spring:\n  security:\n    oauth2:\n      resourceserver:\n        jwt:\n          issuer-uri: http://auth-service:9000`,
    codeTitle: 'SecurityConfig.java：保护后端接口',
    code: `@Configuration\n@EnableWebSecurity\nclass SecurityConfig {\n  @Bean\n  SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {\n    return http\n      .csrf(csrf -> csrf.disable())\n      .authorizeHttpRequests(auth -> auth\n        .requestMatchers("/actuator/health").permitAll()\n        .requestMatchers("/api/admin/**").hasRole("ADMIN")\n        .anyRequest().authenticated())\n      .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))\n      .build();\n  }\n}`,
    notes: ['本项目当前的 JWT/OAuth2 登录是教学模拟端点；接入真实授权服务器时，应使用 Spring Security OAuth2 Resource Server。'],
  },
  nacos: {
    title: 'Nacos 注册发现与配置中心',
    summary: '服务启动时注册实例，客户端按服务名发现地址；公共配置放入 Nacos，并在启动阶段导入。',
    steps: ['先运行 docker compose up -d nacos；宿主机打开 http://localhost:8080，容器内服务互访使用 nacos:8848。', '在控制台进入“配置管理 → 配置列表 → 新建配置”，Data ID 填 common-dev.yaml，Group 使用 DEFAULT_GROUP，配置格式选 YAML。', '本地配置至少保留 Nacos 地址和导入配置所需的标识；密码通过环境变量注入。'],
    configTitle: 'application.yml：注册服务并导入远程配置',
    config: `spring:\n  application:\n    name: account-service\n  cloud:\n    nacos:\n      discovery:\n        server-addr: \${NACOS_ADDR:localhost:8848}\n      config:\n        server-addr: \${NACOS_ADDR:localhost:8848}\n        file-extension: yaml\n\nspring.config.import: optional:nacos:account-service.yaml`,
    codeTitle: 'UserController.java：提供可被其他服务发现的接口',
    code: `@RestController\n@RequestMapping("/users")\nclass UserController {\n  @GetMapping("/{id}")\n  UserView getById(@PathVariable long id) {\n    return userService.getById(id);\n  }\n}`,
    notes: ['Nacos 地址必须先在本地 application.yml 或环境变量提供；远程配置不能负责定位它自己。容器内使用 nacos:8848，从宿主机运行服务时用 localhost:8848。', '配置变更是否实时刷新取决于配置方式和客户端监听能力，密钥等敏感信息不要提交到 Git。'],
  },
  gateway: {
    title: 'Spring Cloud Gateway 网关',
    summary: 'Gateway 作为统一 HTTP 入口，根据路径把流量转发到注册中心中的服务，并集中处理跨服务的过滤逻辑。',
    steps: ['网关模块使用 spring-cloud-starter-gateway 与 Nacos Discovery 依赖。', '路由通过 lb://服务名 使用 Nacos 注册发现；本地容器网络也要能访问注册中心。', '认证、请求 ID、限流等放在 GlobalFilter；业务校验仍应由后端服务负责。'],
    configTitle: 'application.yml：按服务名配置路由',
    config: `server:\n  port: 8081\nspring:\n  cloud:\n    gateway:\n      server:\n        webflux:\n          routes:\n            - id: account-service\n              uri: lb://account-service\n              predicates:\n                - Path=/api/auth/**,/api/user/**,/api/users/**,/api/menu/**,/api/menus/**,/api/admin/rbac/**,/uploads/**\n            - id: form-service\n              uri: lb://form-service\n              predicates:\n                - Path=/api/forms/**`,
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
    summary: '通过 Controller、Service、Repository 分层提供接口；参数化 SQL 防止注入，分页参数必须限制范围。',
    steps: ['请求对象与数据库实体分开，校验输入后再进入业务层。', '分页查询同时返回 items 和 total；排序字段使用白名单，不能直接拼接用户传来的列名。', '事务放在 Service 的业务边界，异常统一转换为 API 响应。'],
    configTitle: 'application.yml：通过环境变量连接数据库',
    config: `spring:\n  datasource:\n    url: \${DB_URL:jdbc:mysql://localhost:3306/learning_platform}\n    username: \${DB_USERNAME:learning}\n    password: \${DB_PASSWORD:learning_pass}\n    hikari:\n      maximum-pool-size: 10`,
    codeTitle: 'Spring MVC 分页接口示例',
    code: `@RestController\n@RequestMapping("/api/products")\nclass ProductController {\n  private final ProductService service;\n\n  @GetMapping\n  PageResult<ProductView> list(\n      @RequestParam(defaultValue = "1") int page,\n      @RequestParam(defaultValue = "20") int size) {\n    int safePage = Math.max(1, page);\n    int safeSize = Math.min(100, Math.max(1, size));\n    return service.findPage(safePage, safeSize);\n  }\n}`,
    notes: ['本仓库的 /api/forms CRUD 是可运行实现；课程代码展示推荐的分层结构。', '数据库迁移在团队项目中使用 Flyway 或 Liquibase 管理，不依赖应用启动时随意改表。'],
  },
  redis: {
    title: 'Redis 缓存与高可用',
    summary: 'Redis 适用于缓存、短期状态和计数器。持久化、复制和哨兵分别解决数据恢复、读扩展/副本和故障转移。',
    steps: ['单机开发使用 AOF 持久化；生产按数据可恢复要求选择 AOF/RDB 策略并监控磁盘。', '主从复制本身不自动选主；Sentinel 监控主节点并在故障时完成主从切换。', '缓存要设计 TTL、穿透/击穿保护和失效策略；不要将 Redis 当作唯一业务数据库。'],
    configTitle: 'Spring Boot Redis 客户端配置',
    config: `spring:\n  data:\n    redis:\n      host: \${REDIS_HOST:localhost}\n      port: \${REDIS_PORT:6379}\n      password: \${REDIS_PASSWORD:}\n      timeout: 2s\n\n# redis.conf 常见持久化配置\nappendonly yes\nappendfsync everysec`,
    codeTitle: 'StringRedisTemplate 缓存示例',
    code: `@Service\nclass ProductCache {\n  private final StringRedisTemplate redis;\n  ProductCache(StringRedisTemplate redis) { this.redis = redis; }\n\n  void cacheName(long id, String name) {\n    redis.opsForValue().set("product:" + id, name, Duration.ofMinutes(10));\n  }\n\n  String findName(long id) {\n    return redis.opsForValue().get("product:" + id);\n  }\n}`,
    notes: ['本地 Compose 已为 Redis 开启 AOF；Sentinel/主从用于后续高可用章节，应按至少三个 Sentinel 节点部署。'],
  },
  mq: {
    title: '消息队列与异步处理',
    summary: '消息队列解耦生产者和消费者，适合异步任务、削峰和事件通知；消息可靠性需要生产端确认、持久化和幂等消费共同保证。',
    steps: ['定义稳定的事件契约，消息中包含业务 ID 与事件版本。', '使用确认机制、重试和死信队列处理发送失败与持续失败的消息。', '消费者按业务键实现幂等；跨数据库和 MQ 使用 Outbox 等方案避免双写不一致。'],
    configTitle: 'RabbitMQ 连接配置示例',
    config: `spring:\n  rabbitmq:\n    host: \${RABBITMQ_HOST:localhost}\n    port: \${RABBITMQ_PORT:5672}\n    username: \${RABBITMQ_USERNAME:learning}\n    password: \${RABBITMQ_PASSWORD:learning_pass}\n    publisher-confirm-type: correlated\n    publisher-returns: true`,
    codeTitle: '后端生产消息与消费消息',
    code: `@Component\nclass OrderEvents {\n  private final RabbitTemplate rabbit;\n  OrderEvents(RabbitTemplate rabbit) { this.rabbit = rabbit; }\n\n  void publishCreated(long orderId) {\n    rabbit.convertAndSend("order.events", "order.created",\n      new OrderCreated(orderId));\n  }\n\n  @RabbitListener(queues = "order.created.queue")\n  void onCreated(OrderCreated event) {\n    // 先检查 eventId 是否已处理，再执行业务\n    notificationService.sendOnce(event.orderId());\n  }\n}`,
    notes: ['消息队列技术有 RabbitMQ、Kafka 等选择；本段以 RabbitMQ 展示 Spring AMQP 写法。', '发送成功不代表业务处理完成；生产端确认、消费 ACK、重试和幂等都要覆盖。'],
  },
  logging: {
    title: '日志、审计与链路追踪',
    summary: '使用结构化日志和统一关联 ID 串起 Gateway 与微服务调用；业务审计记录操作主体和结果，但避免写入密码、令牌等敏感信息。',
    steps: ['日志输出到 stdout，由容器平台采集；按环境配置级别和滚动策略。', 'MDC 放入 traceId，Feign 调用传递 trace header，日志平台按 traceId 检索。', '审计日志记录谁在何时对什么资源执行何操作以及结果，注意脱敏和访问控制。'],
    configTitle: 'logback-spring.xml：控制台结构化日志',
    config: `<configuration>\n  <appender name="JSON" class="ch.qos.logback.core.ConsoleAppender">\n    <encoder class="net.logstash.logback.encoder.LogstashEncoder">\n      <includeMdcKeyName>traceId</includeMdcKeyName>\n      <includeMdcKeyName>userId</includeMdcKeyName>\n    </encoder>\n  </appender>\n  <root level="INFO"><appender-ref ref="JSON" /></root>\n</configuration>`,
    codeTitle: '过滤器设置并清理 MDC',
    code: `try {\n  MDC.put("traceId", request.getHeader("X-Trace-Id"));\n  MDC.put("userId", currentUser.id());\n  filterChain.doFilter(request, response);\n} finally {\n  MDC.remove("traceId");\n  MDC.remove("userId");\n}`,
    notes: ['日志查看页面应调用受保护的后端分页检索接口，限制查询时间范围并对敏感字段脱敏。', '高并发生产环境可组合 OpenTelemetry、Micrometer Tracing 和集中式日志平台。'],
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
