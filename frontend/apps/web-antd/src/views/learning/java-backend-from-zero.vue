<script setup lang="ts">
import { RouterLink } from 'vue-router';

const setupSteps = [
  { title: '安装 JDK 17', detail: '项目使用 Java 17。安装后新开终端执行 java -version。IDEA 的 Project SDK 和 Maven Runner JDK 也要选 17。' },
  { title: '安装 IntelliJ IDEA', detail: '用 IDEA 打开桌面 spring-cloud-learning/backend/pom.xml。若弹出 Maven 项目导入提示，选择 Load/Trust；等待依赖索引完成。' },
  { title: '安装 Docker Desktop', detail: '启动 Docker Desktop，并确认 docker version 能返回 Client 和 Server。Compose 会替你运行 MySQL、Nacos、Redis、RabbitMQ、replica 与 Sentinel。' },
  { title: '安装 HexHub（数据库客户端）', detail: '不需要另外安装 MySQL Server；Compose 已运行 MySQL。HexHub 只负责连接、浏览和执行 SQL，不是数据库服务。' },
  { title: '确认环境', detail: '终端运行 java -version、mvn -version、docker compose version。Maven 依赖下载第一次可能需要几分钟。' },
];

const annotationRows = [
  { name: '@SpringBootApplication', file: 'Application.java（启动类）', meaning: '组合配置类、自动配置与组件扫描。一般一个 Spring Boot 应用一个。', avoid: '不要把业务代码全部放在启动类。' },
  { name: '@RestController', file: 'controller/*.java', meaning: '声明 REST 控制器；方法返回值会被序列化为 JSON 响应。', avoid: '不要在 Controller 直接写长 SQL 或复杂业务。' },
  { name: '@RequestMapping', file: 'controller/*.java', meaning: '定义控制器或方法共同的 URL 前缀；类级 /api/forms + 方法级 /{id} 组成完整 URL。', avoid: '路径要与 Gateway 转发规则一致。' },
  { name: '@GetMapping / @PostMapping / @PutMapping / @DeleteMapping', file: 'controller/*.java', meaning: '把 HTTP 方法映射到 Java 方法：读、创建、修改、删除。', avoid: '不要用 GET 修改数据库状态。' },
  { name: '@RequestBody', file: 'Controller 参数', meaning: '把 HTTP JSON 请求体转换为 DTO。', avoid: '请求 DTO 要单独定义并做校验。' },
  { name: '@PathVariable / @RequestParam', file: 'Controller 参数', meaning: '分别读取 URL 路径变量 / 查询参数，例如 /forms/12 和 ?page=1。', avoid: '让参数名与 URL 模板显式对应，避免歧义。' },
  { name: '@Valid + @NotBlank / @Size', file: 'Controller + dto/*.java', meaning: '触发 DTO 校验，让非法数据在进入业务逻辑前失败。', avoid: '不要只依赖前端校验；客户端可以绕过页面直接请求 API。' },
  { name: '@Service', file: 'service/impl/*.java', meaning: '把业务类注册为 Spring Bean，Controller 可通过构造器注入它。', avoid: '优先构造器注入，不要到处 new Service。' },
  { name: '@Transactional', file: 'service/impl/*.java', meaning: '在同一个数据库事务中提交或回滚一组写操作。', avoid: '只适合事务边界清晰的方法；不要把远程 HTTP 调用包进长事务。' },
  { name: '@Mapper / BaseMapper<T>', file: 'mapper/*.java', meaning: '让 MyBatis 扫描数据库访问接口；MyBatis-Plus 提供按实体类型的 CRUD。', avoid: '复杂查询用 Mapper 明确表达，别把数据库细节塞进 Controller。' },
  { name: '@TableName / @TableId / @TableField', file: 'entity/*.java', meaning: '说明实体对应的表、主键和特殊列名。', avoid: 'Entity 是持久化对象，不等于 HTTP DTO/VO。' },
  { name: '@PreAuthorize', file: 'Controller 方法', meaning: '方法调用前检查当前登录用户权限码；要启用方法级安全。', avoid: '前端隐藏按钮不能代替后端授权。' },
  { name: '@Configuration + @Bean', file: 'config/*.java', meaning: '在配置类里显式创建 Spring 管理的对象，例如分页插件、Rabbit 队列。', avoid: '只配置需要改变默认行为或声明基础设施的对象。' },
  { name: '@FeignClient', file: 'client/*.java', meaning: '声明式 HTTP 客户端；服务名由 Nacos/LoadBalancer 找到实例。', avoid: '设置超时；写操作重试前必须考虑幂等。' },
  { name: '@RabbitListener', file: 'message consumer', meaning: '把 Java 方法注册为队列消费者。', avoid: '消费者必须幂等，并处理重试和死信。' },
];

const fileSteps = [
  { path: 'backend/common/src/main/java/com/learning/cloud/api/ApiResponse.java', role: '统一接口响应', code: `public record ApiResponse<T>(int code, T data, String message) { }

// 所有服务对外都返回 code、data、message；
// 成功 code=0，前端拦截器从 data 取业务内容。`, why: '公共响应契约让多个微服务和 Vben 前端使用同一协议；校验错误、未登录、无权限也返回相同字段。' },
  { path: 'backend/common-web/src/main/java/com/learning/cloud/web/ApiResponseAdvice.java', role: '统一 HTTP 返回包装', code: `@ControllerAdvice
public class ApiResponseAdvice implements ResponseBodyAdvice<Object> {
  public Object beforeBodyWrite(Object body, ...) {
    if (body instanceof ApiResponse<?>) return body;
    return ApiResponse.success(body);
  }
}`, why: 'account-service 和 form-service 依赖同一份 MVC 包装，避免每个微服务复制 Advice；Gateway 使用 WebFlux，不依赖 common-web。' },
  { path: 'backend/mybatis-support/src/main/java/com/learning/cloud/mybatis/MybatisPageHelper.java', role: '统一分页执行', code: `PageQuery request = PageQuery.of(page, size);
return MybatisPageHelper.select(request,
    current -> mapper.selectPage(current, conditions))
    .map(FormItemVo::from);

// 多表查询模式示意：自定义 Mapper + XML 定义 selectSummaryPage
return MybatisPageHelper.select(request,
    current -> mapper.selectSummaryPage(current, filters));`, why: '封装统一规范输入、调用 Mapper 和组装分页输出。Wrapper/XML 仍由业务负责表达具体查询，因此简单条件查询和复杂多表查询都能复用。' },
  { path: 'backend/common/src/main/java/com/learning/cloud/api/PageResult.java', role: '统一分页结构', code: `public record PageResult<T>(List<T> items, long total, int page, int size, long totalPages) { }

return PageResult.of(items, total, page, size);`, why: '所有服务统一使用从 1 开始的 page、每页条数 size、结果 items、总数 total 和总页数 totalPages。' },
  { path: 'backend/account-service/src/main/resources/schema.sql（当前仓库共享演示初始化）', role: '先设计表', code: `CREATE TABLE demo_form (\n  id BIGINT PRIMARY KEY AUTO_INCREMENT,\n  name VARCHAR(120) NOT NULL,\n  description TEXT,\n  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,\n  deleted TINYINT NOT NULL DEFAULT 0,\n  KEY idx_demo_form_deleted_id (deleted, id),\n  KEY idx_demo_form_deleted_created_id (deleted, created_at, id)\n);`, why: '这是仓库当前演示表结构。设计新表时应按业务限制选择有界类型、非空/默认值、唯一约束和索引；本项目为了单机快速启动暂用共享初始化 SQL，生产按服务归属改成 form-service 自己的 Flyway/Liquibase migration。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/dto/FormPageQueryDto.java', role: '绑定筛选条件', code: `public class FormPageQueryDto {
  private int page = 1;
  private int size = 10;
  private String keyword;
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate startDate;
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate endDate;
}`, why: '查询 DTO 除分页外还包含名称和创建时间范围；Controller 通过 @ModelAttribute 从 URL 参数绑定，Service 再按条件构造查询。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/dto/FormSaveDto.java', role: '定义输入', code: `public record FormSaveDto(\n    @NotBlank @Size(max = 120) String name,\n    String description) {}`, why: 'DTO 是用户提交的内容，校验输入，不把 Entity 直接暴露给 HTTP。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/controller/FormController.java', role: '定义 HTTP 接口', code: `@PostMapping\n@PreAuthorize("hasAuthority('form:create')")\npublic Map<String, Object> create(\n    @Valid @RequestBody FormSaveDto request) {\n  return Map.of("ok", forms.createForm(request) > 0);\n}`, why: 'Controller 负责 URL、HTTP、权限、DTO/VO 转换和调用 Service。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/service/FormService.java', role: '声明业务能力', code: `public interface FormService {\n  long createForm(FormSaveDto request);\n  PageResult<FormItemVo> pageForms(FormPageQueryDto query);\n}`, why: '接口说明业务层能做什么，Controller 只依赖这个契约。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/service/impl/FormServiceImpl.java', role: '实现业务规则', code: `@Service\npublic class FormServiceImpl implements FormService {\n  private final DemoFormMapper mapper;\n  public FormServiceImpl(DemoFormMapper mapper) {\n    this.mapper = mapper;\n  }\n\n  @Override @Transactional\n  public long createForm(FormSaveDto request) {\n    DemoForm row = new DemoForm();\n    row.setName(request.name().trim());\n    row.setDescription(request.description() == null\n        ? "" : request.description());\n    mapper.insert(row);\n    return row.getId();\n  }\n}`, why: '把 DTO 转成 Entity，执行业务规则，再调用 Mapper；写操作事务在这一层。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/mapper/DemoFormMapper.java', role: '操作数据库', code: `public interface DemoFormMapper\n    extends BaseMapper<DemoForm> {\n  // insert、selectById、updateById、deleteById\n  // deleteById 根据 @TableLogic 将 deleted 设为 1。\n}`, why: 'Mapper 负责持久化；简单 CRUD 不必重复手写 SQL。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/entity/DemoForm.java', role: '映射数据库行', code: `@TableName("demo_form")\npublic class DemoForm {\n  @TableId(type = IdType.AUTO)\n  private Long id;\n  private String name;\n  private String description;\n  @TableField("created_at")\n  private LocalDateTime createdAt;\n  @TableLogic(value = "0", delval = "1")\n  private Integer deleted;\n  // getter / setter\n}`, why: 'Entity 的字段与数据库列对应；不要把密码、内部状态等不该返回的列直接作为响应。' },
  { path: 'backend/form-service/src/main/java/com/learning/cloud/vo/FormItemVo.java', role: '定义输出', code: `public record FormItemVo(\n    Long id, String name, String description,\n    LocalDateTime createdAt) {\n  public static FormItemVo from(DemoForm row) {\n    return new FormItemVo(row.getId(), row.getName(),\n        row.getDescription(), row.getCreatedAt());\n  }\n}`, why: 'VO 是专门给调用方看的响应字段；用 from 显式决定返回哪些信息。' },
];

const structure = `backend/\n├─ common/              API 响应/分页契约与 JWT 工具\n├─ common-web/          Spring MVC 统一响应/异常处理\n├─ mybatis-support/     MyBatis-Plus 通用分页执行器\n├─ gateway-service/     唯一 API 入口、转发路由\n├─ account-service/     登录、用户、菜单、RBAC\n└─ form-service/        CRUD、秒杀、演示业务\n   └─ src/main/\n      ├─ java/com/learning/cloud/\n      │  ├─ controller/  HTTP 路由和权限\n      │  ├─ dto/         请求格式和校验\n      │  ├─ service/     业务接口\n      │  ├─ service/impl/业务实现\n      │  ├─ mapper/      MyBatis 数据访问\n      │  ├─ entity/      数据库表映射\n      │  ├─ vo/          HTTP 响应格式\n      │  ├─ client/      OpenFeign 远程客户端\n      │  └─ config/      Spring 基础设施配置\n      └─ resources/\n         ├─ application.yml  端口、数据源、Nacos 等\n         └─ schema.sql       表结构和演示数据`;

const apiFlow = `POST /api/forms\n  └─ Gateway :8081 按 Path 转发给 form-service :8083\n       └─ FormController.create(@RequestBody FormSaveDto)\n            └─ FormService.createForm(dto)\n                 ├─ DTO → DemoForm Entity\n                 ├─ DemoFormMapper.insert(entity)\n                 └─ MySQL demo_form\n       ← 返回 { code: 0, data: { ok: true }, message: "OK" }`;

const startupFiles = [
  { path: 'backend/form-service/src/main/java/com/learning/cloud/FormServiceApplication.java', label: '服务启动类', code: `@SpringBootApplication\n@EnableFeignClients\n@MapperScan("com.learning.cloud.mapper")\npublic class FormServiceApplication {\n  public static void main(String[] args) {\n    SpringApplication.run(FormServiceApplication.class, args);\n  }\n}`, explain: 'main 是 Java 入口；SpringApplication 创建容器。组件扫描找到 @Service/@RestController；MapperScan 让 MyBatis 创建 Mapper 代理；EnableFeignClients 扫描远程客户端。' },
  { path: 'backend/form-service/src/main/resources/application.yml', label: '本机开发配置', code: `server:\n  port: 8083\nspring:\n  application:\n    name: form-service\n  datasource:\n    url: jdbc:mysql://localhost:3306/learning_platform?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai\n    username: learning\n    password: learning_pass\n  data:\n    redis:\n      host: localhost\n      port: 6379\n  cloud:\n    nacos:\n      discovery:\n        server-addr: localhost:8848`, explain: 'IDEA 在 Windows 宿主机运行，连接 Docker 暴露的 localhost 端口。不要把 localhost 换成容器服务名。密码正式环境应从环境变量或密钥系统读取。' },
  { path: 'backend/form-service/pom.xml 与 backend/pom.xml', label: 'Maven 依赖', code: `<parent>\n  <groupId>com.learning</groupId>\n  <artifactId>spring-cloud-learning</artifactId>\n</parent>\n<dependencies>\n  spring-boot-starter-web\n  spring-boot-starter-security\n  mybatis-plus-spring-boot3-starter\n  spring-boot-starter-data-redis\n  spring-boot-starter-amqp\n  spring-cloud-starter-openfeign\n  spring-cloud-starter-alibaba-nacos-discovery\n  mysql-connector-j\n</dependencies>`, explain: 'backend/pom.xml 统一管理 Java、Spring Boot、Spring Cloud 版本并列出服务模块；form-service/pom.xml 只声明该服务需要的库。Maven 下载依赖、编译并打包。' },
];

const javaWords = [
  { word: 'package / import', text: 'package 声明类属于哪个命名空间，通常与目录一致；import 让文件能使用其他包里的类型。' },
  { word: 'class / interface', text: 'class 是对象类型和实现代码；interface 先定义能力契约，具体 class 用 implements 实现。FormController 依赖 FormService 接口。' },
  { word: '构造器注入', text: '形如 FormServiceImpl(DemoFormMapper mapper) 的同名构造方法；Spring 自动把已注册的 Mapper 传进来。不要在业务代码里手动 new Mapper。' },
  { word: '类型 / 泛型', text: 'String 是文本，Long 是较大的整数，boolean 是真假；List<FormItemVo> 表示一组 VO，PageResult<T> 中的 T 表示可复用的元素类型。' },
  { word: 'record', text: 'Java record 用较少代码定义主要用于传数据的不可变类型；项目 DTO/VO 常用它。' },
  { word: 'return / exception', text: 'return 把结果交给调用方；异常表示当前流程无法正常完成。输入问题用校验，业务层不要静默吞掉数据库异常。' },
];
</script>

<template>
  <main class="space-y-6 p-6 text-foreground">
    <header class="rounded-xl border border-border bg-card p-6 text-card-foreground">
      <p class="text-sm font-medium text-primary">零基础动手手册</p>
      <h1 class="mt-2 text-3xl font-semibold">Java 后端从 0 开始：装环境、读项目、写接口</h1>
      <p class="mt-3 max-w-5xl leading-7 text-muted-foreground">跟着本页做，逐步知道 Java 服务如何运行、注解改变什么、一个接口为什么拆成多个文件，以及每个文件怎样调用下一个。示例直接对照本项目的 MyBatis-Plus 表单 CRUD。</p>
      <div class="mt-4 flex flex-wrap gap-3"><RouterLink to="/learning/learning-path" class="rounded-md border border-border px-4 py-2">返回总学习路线</RouterLink><RouterLink to="/learning/mysql" class="rounded-md bg-primary px-4 py-2 font-medium text-primary-foreground">继续学 MySQL 与 CRUD</RouterLink></div>
    </header>

    <section class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <h2 class="text-xl font-semibold">一、先把开发环境准备好</h2>
      <div class="mt-4 grid gap-3 md:grid-cols-2 xl:grid-cols-3">
        <article v-for="(step, index) in setupSteps" :key="step.title" class="rounded-lg border border-border p-4">
          <p class="text-xs font-semibold text-primary">第 {{ index + 1 }} 步</p><h3 class="mt-2 font-medium">{{ step.title }}</h3><p class="mt-2 text-sm leading-6 text-muted-foreground">{{ step.detail }}</p>
        </article>
      </div>
      <div class="mt-4 rounded-lg bg-muted p-4"><h3 class="font-medium">本项目的基础设施一键启动</h3><pre class="mt-2 overflow-auto text-sm"><code>docker compose up -d mysql nacos redis rabbitmq redis-replica redis-sentinel-1 redis-sentinel-2 redis-sentinel-3</code></pre><p class="mt-2 text-sm leading-6 text-muted-foreground">HexHub 连接 MySQL：127.0.0.1:3306，数据库 learning_platform。Nacos 控制台 localhost:8080；RabbitMQ 管理台 localhost:15672。不要使用 docker compose down -v，除非你确定要删除数据库卷。</p></div>
      <div class="mt-4 grid gap-4 md:grid-cols-2">
        <div class="rounded-lg border border-border p-4"><h3 class="font-medium">IDEA 打开和启动</h3><ol class="mt-2 list-decimal space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>Open 项目目录里的 backend/pom.xml，让 IDEA 导入 Maven 多模块项目。</li><li>Project Structure → Project SDK 选 JDK 17；Maven Runner 的 JRE 也选 17。</li><li>确认 Run 窗口里有 Account Service、Form Service、Gateway Service 三个 Spring Boot 配置。</li><li>先启动 account-service，再启动 form-service，最后启动 gateway-service；确认端口 8082、8083、8081。</li><li>浏览器只访问 Gateway 的 8081；服务直连用于排查，不是前端默认入口。</li></ol></div>
        <div class="rounded-lg border border-border p-4"><h3 class="font-medium">如果项目启动失败，按顺序查</h3><ol class="mt-2 list-decimal space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>IDEA Project SDK 是否 17，Maven 是否使用同一个 JDK。</li><li>docker compose ps：MySQL 是否 healthy、Nacos/Redis/RabbitMQ 是否 running。</li><li>端口是否被其他程序占用；本项目默认不使用额外认证端口校验。</li><li>查看 Run 控制台第一条 Caused by；从最早的根因开始修复。</li><li>数据库连接错误时用 HexHub 测 learning / learning_pass，别只看数据库客户端是否打开。</li></ol></div>
      </div>
    </section>

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground"><h2 class="text-xl font-semibold">二、看懂仓库结构</h2><p class="mt-2 text-sm leading-6 text-muted-foreground">每个服务是独立 Spring Boot 应用；Controller、Service、Mapper 是一个服务内部的调用层，不是三个微服务。</p><pre class="mt-4 overflow-auto rounded-lg bg-muted p-4 text-sm leading-6"><code>{{ structure }}</code></pre></article>
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground"><h2 class="text-xl font-semibold">三、请求会经过哪些文件</h2><p class="mt-2 text-sm leading-6 text-muted-foreground">以新增表单为例：浏览器传 JSON，网关选择服务，Controller 读请求，Service 处理业务，Mapper 持久化。</p><pre class="mt-4 overflow-auto rounded-lg bg-muted p-4 text-sm leading-6"><code>{{ apiFlow }}</code></pre><div class="mt-4 rounded-lg border border-border p-4 text-sm leading-6 text-muted-foreground"><strong class="text-foreground">如何顺着项目读：</strong>先打开 FormController.create，跟进 forms.createForm；再看 FormServiceImpl 构造器注入的 DemoFormMapper；最后看 DemoForm 的表映射和 schema.sql 的 demo_form 表。响应则沿 VO 回到 Controller。</div></article>
    </section>

    <section class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <h2 class="text-xl font-semibold">四、Java 文件怎么组成？服务怎样启动？</h2>
      <div class="mt-4 grid gap-3 md:grid-cols-2 xl:grid-cols-3"><article v-for="item in javaWords" :key="item.word" class="rounded-lg border border-border p-4"><h3 class="font-mono font-semibold text-primary">{{ item.word }}</h3><p class="mt-2 text-sm leading-6 text-muted-foreground">{{ item.text }}</p></article></div>
      <div class="mt-4 space-y-3"><article v-for="item in startupFiles" :key="item.path" class="overflow-hidden rounded-lg border border-border"><div class="border-b border-border bg-muted/60 px-4 py-3"><h3 class="font-semibold">{{ item.label }}</h3><code class="break-all text-xs text-primary">{{ item.path }}</code></div><p class="px-4 pt-3 text-sm leading-6 text-muted-foreground">{{ item.explain }}</p><pre class="m-4 overflow-auto rounded-md bg-muted p-4 text-sm leading-6"><code>{{ item.code }}</code></pre></article></div>
    </section>

    <section class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <h2 class="text-xl font-semibold">五、常用注解：记住它放在哪层、解决什么问题</h2>
      <p class="mt-2 text-sm text-muted-foreground">注解是给 Spring、MyBatis 或 Java 验证框架看的元数据；框架启动或请求时读取它，然后替你完成注册、路由、校验、事务等工作。</p>
      <div class="mt-4 overflow-x-auto"><table class="w-full min-w-[900px] text-left text-sm"><thead class="border-b border-border text-muted-foreground"><tr><th class="p-3">注解</th><th class="p-3">常放文件</th><th class="p-3">含义</th><th class="p-3">初学常见错误</th></tr></thead><tbody><tr v-for="row in annotationRows" :key="row.name" class="border-b border-border/70 align-top"><td class="p-3 font-mono text-primary">{{ row.name }}</td><td class="p-3">{{ row.file }}</td><td class="p-3 leading-6">{{ row.meaning }}</td><td class="p-3 leading-6 text-muted-foreground">{{ row.avoid }}</td></tr></tbody></table></div>
    </section>

    <section class="space-y-4 rounded-xl border border-border bg-card p-5 text-card-foreground">
      <div><h2 class="text-xl font-semibold">六、照着写一个接口：新增表单</h2><p class="mt-2 text-sm leading-6 text-muted-foreground">按顺序完成下方文件。一次只写一层并编译检查；文件包路径以项目源码为准。表结构先定，再写 DTO、接口和业务逻辑。</p></div>
      <article v-for="(step, index) in fileSteps" :key="step.path" class="overflow-hidden rounded-lg border border-border">
        <div class="flex flex-wrap items-center justify-between gap-2 border-b border-border bg-muted/60 px-4 py-3"><h3 class="font-semibold">{{ index + 1 }}. {{ step.role }}</h3><code class="break-all text-xs text-primary">{{ step.path }}</code></div>
        <p class="px-4 pt-3 text-sm leading-6 text-muted-foreground">{{ step.why }}</p><pre class="m-4 overflow-auto rounded-md bg-muted p-4 text-sm leading-6"><code>{{ step.code }}</code></pre>
      </article>
      <article class="rounded-lg border border-border p-4"><h3 class="font-semibold">文件之间怎么引用？</h3><ol class="mt-2 list-decimal space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>Controller 用构造器参数 <code>FormService</code>；Spring 根据 <code>@Service</code> 找到实现类并注入。</li><li><code>FormServiceImpl</code> 实现接口，并通过构造器拿到 <code>DemoFormMapper</code>。</li><li>Mapper 的泛型是 <code>DemoForm</code>，MyBatis-Plus 由 Entity 的 <code>@TableName</code> 知道表名。</li><li>DTO 与 Entity 之间显式复制字段；数据库返回的 Entity 转成 VO，再作为 JSON 回给客户端。</li><li>新增字段时一起检查：SQL 列、Entity、DTO、Service 映射、VO、前端显示和示例数据。</li></ol></article>
    </section>

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground"><h2 class="text-xl font-semibold">七、设计表结构：先讲清楚业务关系</h2><p class="mt-2 text-sm leading-6 text-muted-foreground">例：用户可以有多个角色，一个角色可以给很多用户；角色也能拥有多个权限。多对多关系要拆成连接表。</p>
        <div class="mt-4 overflow-x-auto"><svg class="min-w-[700px]" viewBox="0 0 800 245" role="img" aria-label="RBAC 用户角色权限 ER 图"><defs><marker id="db-arrow" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto"><path d="M0 0 L0 6 L9 3 z" fill="hsl(var(--muted-foreground))"/></marker></defs><g fill="hsl(var(--card))" stroke="hsl(var(--border))" stroke-width="2"><rect x="25" y="76" width="150" height="92" rx="10"/><rect x="220" y="18" width="175" height="80" rx="10"/><rect x="220" y="144" width="175" height="80" rx="10"/><rect x="470" y="76" width="150" height="92" rx="10"/><rect x="645" y="76" width="135" height="92" rx="10"/></g><g fill="hsl(var(--foreground))" font-size="14" text-anchor="middle"><text x="100" y="105"><tspan x="100">demo_user</tspan><tspan x="100" dy="23">PK id</tspan><tspan x="100" dy="21">username UNIQUE</tspan></text><text x="307" y="50"><tspan x="307">sys_user_role</tspan><tspan x="307" dy="22">PK(user_id, role_id)</tspan></text><text x="307" y="176"><tspan x="307">sys_role_permission</tspan><tspan x="307" dy="22">PK(role_id, permission_id)</tspan></text><text x="545" y="105"><tspan x="545">sys_role</tspan><tspan x="545" dy="23">PK id / UNIQUE code</tspan></text><text x="712" y="105"><tspan x="712">sys_permission</tspan><tspan x="712" dy="23">PK id / UNIQUE code</tspan></text></g><g fill="none" stroke="hsl(var(--muted-foreground))" stroke-width="2" marker-end="url(#db-arrow)"><path d="M175 105 L215 67"/><path d="M395 67 L465 105"/><path d="M545 168 L395 184"/><path d="M395 184 L640 122"/></g><text x="400" y="240" fill="hsl(var(--muted-foreground))" font-size="13" text-anchor="middle">连接表用复合主键阻止重复关系；外键/索引按真实一致性和查询需要建立。</text></svg></div>
        <ul class="mt-3 list-disc space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>字段选适当类型与长度；可空与默认值要符合业务，不要所有字段都 TEXT。</li><li>主键唯一标识记录；业务唯一性用 UNIQUE，例如账号、活动+用户名。</li><li>索引服务于查询：WHERE、JOIN、排序；写入会维护索引，所以不要盲目加。</li><li>一张表描述一种主要实体；重复出现的用户信息通常拆成用户表，用 ID 引用。</li></ul>
      </article>
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground"><h2 class="text-xl font-semibold">八、表结构优化与查询调优</h2><ol class="mt-3 list-decimal space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>先观察业务查询：哪些字段等值过滤、范围过滤、JOIN、排序、分页。</li><li>根据高频查询建立联合索引，顺序通常从等值条件到范围/排序字段；遵守最左前缀。</li><li>用 EXPLAIN 看是否命中索引、扫描行数和排序；用真实数据量验证，不凭直觉。</li><li>列表只查需要的列；分页限制最大 size；避免循环里每条记录再查一次（N+1）。</li><li>高频写入表减少冗余索引；审计表按时间查询可加 created_at 索引，并规划归档。</li><li>慢查询先改善 SQL 和索引；缓存不能替代正确约束和事务。</li></ol><pre class="mt-4 overflow-auto rounded-md bg-muted p-4 text-sm"><code>-- 先看当前查询是否使用主键/索引\nEXPLAIN SELECT id, name, created_at\nFROM demo_form\nWHERE id > 0\nORDER BY id DESC\nLIMIT 20;\n\n-- 如果“按名称精确查并按 id 排序”是高频查询，\n-- 再评估 (name, id) 联合索引并复查 EXPLAIN\nALTER TABLE demo_form ADD INDEX idx_name_id (name, id);\n\n-- 库存服务的最终条件预留；同时在本地事务更新 reserved_stock\nUPDATE inventory_stock\nSET available_stock = available_stock - 1, reserved_stock = reserved_stock + 1\nWHERE product_id = 1001 AND available_stock >= 1;</code></pre></article>
    </section>

    <section class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <h2 class="text-xl font-semibold">九、什么时候分库分表？先拆服务数据归属，再考虑水平拆分</h2>
      <div class="mt-3 grid gap-4 xl:grid-cols-2"><article class="rounded-lg border border-border p-4"><h3 class="font-semibold">微服务分库：每个服务拥有自己的数据</h3><p class="mt-2 text-sm leading-6 text-muted-foreground">account-service 写用户/RBAC，form-service 写表单；product、cart、inventory、order、payment 服务分别拥有自己的业务表。其他服务通过 OpenFeign API 或领域事件读取所需数据，不应直接跨服务改对方表。初期可以共用 MySQL 实例，但逻辑上分库/分 schema，之后再独立部署。</p><div class="mt-3 overflow-x-auto"><svg class="min-w-[600px]" viewBox="0 0 700 155" role="img" aria-label="服务拥有独立数据，通过 API 和消息交互"><defs><marker id="svc-arrow" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto"><path d="M0 0 L0 6 L9 3 z" fill="hsl(var(--muted-foreground))"/></marker></defs><g fill="hsl(var(--card))" stroke="hsl(var(--border))" stroke-width="2"><rect x="25" y="30" width="165" height="76" rx="10"/><rect x="270" y="30" width="165" height="76" rx="10"/><rect x="515" y="30" width="160" height="76" rx="10"/></g><g fill="hsl(var(--foreground))" font-size="14" text-anchor="middle"><text x="107" y="58"><tspan x="107">account-service</tspan><tspan x="107" dy="22">account_db</tspan></text><text x="352" y="58"><tspan x="352">Gateway / Feign / MQ</tspan><tspan x="352" dy="22">服务契约</tspan></text><text x="595" y="58"><tspan x="595">form-service</tspan><tspan x="595" dy="22">form_db</tspan></text></g><g fill="none" stroke="hsl(var(--muted-foreground))" stroke-width="2" marker-end="url(#svc-arrow)"><path d="M190 68 H265"/><path d="M435 68 H510"/></g><text x="350" y="137" fill="hsl(var(--muted-foreground))" font-size="13" text-anchor="middle">数据由所属服务写入；跨服务查询使用 API/事件，避免共享表造成强耦合。</text></svg></div></article>
        <article class="rounded-lg border border-border p-4"><h3 class="font-semibold">水平分表：单表过大且证据充分时再做</h3><p class="mt-2 text-sm leading-6 text-muted-foreground">例如按 user_id 哈希分 4 张订单表。选稳定分片键，让用户自己的订单总能路由到同一分片。跨用户全局查询、全局唯一约束、扩容迁移会更复杂。</p><div class="mt-3 overflow-x-auto"><svg class="min-w-[540px]" viewBox="0 0 620 170" role="img" aria-label="按 user_id 取模把订单分到四张表"><g fill="hsl(var(--card))" stroke="hsl(var(--border))" stroke-width="2"><rect x="30" y="30" width="160" height="60" rx="10"/><rect x="250" y="14" width="150" height="52" rx="9"/><rect x="435" y="14" width="150" height="52" rx="9"/><rect x="250" y="95" width="150" height="52" rx="9"/><rect x="435" y="95" width="150" height="52" rx="9"/></g><g fill="hsl(var(--foreground))" font-size="13" text-anchor="middle"><text x="110" y="55"><tspan x="110">order(user_id)</tspan><tspan x="110" dy="19">shard = user_id % 4</tspan></text><text x="325" y="45">order_00</text><text x="510" y="45">order_01</text><text x="325" y="126">order_02</text><text x="510" y="126">order_03</text></g><g fill="none" stroke="hsl(var(--muted-foreground))" stroke-width="2"><path d="M190 60 L240 40"/><path d="M190 60 L425 40"/><path d="M190 60 L240 120"/><path d="M190 60 L425 120"/></g></svg></div></article></div>
      <div class="mt-4 rounded-lg bg-muted p-4"><h3 class="font-semibold">分库分表实施前先回答</h3><ul class="mt-2 grid gap-2 text-sm leading-6 text-muted-foreground md:grid-cols-2"><li>□ 慢查询、磁盘、锁、连接数哪项已经成为瓶颈？有监控或 EXPLAIN 证据吗？</li><li>□ 分片键是什么？核心查询是否总带分片键？热点用户/租户怎么办？</li><li>□ 全局 ID 用雪花 ID/号段等什么策略？跨分片唯一约束如何保持？</li><li>□ 跨分片分页、聚合、事务、备份和迁移怎样实现？</li></ul><p class="mt-3 text-sm font-medium">学习阶段不要先上分片框架。先掌握正确表设计、索引、分页与服务数据归属，再根据实测增长。</p></div>
    </section>

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground"><h2 class="text-xl font-semibold">十、由单服务走向微服务</h2><ol class="mt-3 list-decimal space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>先在单个 form-service 内把 Controller/Service/Mapper 分层做清楚。</li><li>当业务边界、团队或扩展需求明确，再将独立业务能力拆成 Spring Boot 服务。</li><li>每个服务拥有自己的表和迁移脚本；共享 MySQL 实例不等于共享所有表。</li><li>Gateway 负责外部路由；Nacos 提供注册发现；OpenFeign 做同步服务调用；RabbitMQ 传异步事件。</li><li>跨服务写入不用分布式数据库事务硬绑；使用 Outbox、Saga、幂等、重试、补偿和对账。</li></ol></article>
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground"><h2 class="text-xl font-semibold">十一、完成一个接口的自查清单</h2><ul class="mt-3 list-disc space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>需求、HTTP 方法、URL、请求 JSON、响应 JSON 都明确了吗？</li><li>DTO 有长度/必填校验吗？用户身份和权限由后端验证了吗？</li><li>Service 放了业务规则和事务吗？Controller 是否保持简单？</li><li>表有主键、必填、唯一约束、合适索引、时间字段吗？</li><li>Entity、DTO、VO 是分开的吗？是否返回了不该暴露的字段？</li><li>新建、查询、重复提交、无权限、数据不存在、数据库故障都考虑了吗？</li><li>在 IDEA 编译/启动，打 API，看 Run 日志，再用 HexHub 核对结果了吗？</li></ul></article>
    </section>

    <footer class="flex flex-wrap gap-3 rounded-xl border border-border bg-card p-5 text-card-foreground"><RouterLink to="/learning/mysql" class="rounded-md border border-border px-4 py-2">MySQL 与 CRUD</RouterLink><RouterLink to="/learning/openfeign" class="rounded-md border border-border px-4 py-2">OpenFeign 服务调用</RouterLink><RouterLink to="/learning/seckill" class="rounded-md border border-border px-4 py-2">秒杀实战</RouterLink><RouterLink to="/learning/learning-path" class="rounded-md bg-primary px-4 py-2 text-primary-foreground">全部学习路线</RouterLink></footer>
  </main>
</template>
