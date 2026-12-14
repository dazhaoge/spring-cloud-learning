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
  designRationale?: { decision: string; reason: string; tradeoff: string }[];
  alternatives?: { option: string; advantage: string; downside: string; whenToUse: string }[];
  showRbacFlow?: boolean;
  interviewQuestions?: { question: string; answer: string }[];
  interviewSummary?: string;
  notes: string[];
}

const tutorialInterviewQuestions: Record<string, { question: string; answer: string }[]> = {
  concurrency: [
    { question: '高并发系统主要面对哪些问题？', answer: '高并发不是单纯“线程开得多”，而是在有限 CPU、内存、连接和下游容量下处理大量并发请求。典型问题包括共享状态竞争、线程切换开销、数据库连接耗尽、热点数据争用、排队延迟、超时重试造成的流量放大和部分失败。应先用指标定位瓶颈，再选择限流、排队、并行化、缓存或异步化，不能先盲目增加线程。' },
    { question: '线程安全是什么？常见实现方式有哪些？', answer: '线程安全是多个线程同时访问共享状态时，程序仍满足预期不变量，不出现数据竞争、丢失更新或观察到不一致状态。常见方式是避免共享（不可变对象、局部变量）、使用并发容器/原子类、对临界区加锁，或把状态交给数据库事务等外部权威组件。锁范围应尽量小且有明确不变量，不能只在一个读或写操作上加锁而忽略整个复合操作。' },
    { question: 'Java 内存模型的可见性、有序性、原子性分别是什么？', answer: '原子性指操作不可被观察为部分执行；可见性指一个线程的写入何时对另一线程可见；有序性指编译器、JIT 和 CPU 重排后仍满足语言定义的约束。Java 内存模型通过 synchronized、volatile、final 安全发布和并发工具类规定 happens-before 关系。普通字段的先写后读不自动构成线程间同步。' },
    { question: 'volatile 能保证什么，不能保证什么？', answer: 'volatile 写与后续读取建立可见性和一定的有序性语义，适用于状态标志、停止信号等简单场景。它不保证复合操作原子性，例如 count++ 由读、加、写组成，即使 count 是 volatile 并发时仍会丢失更新。计数可用 AtomicLong/LongAdder，多个字段需要共同维持不变量时通常用锁或不可变快照。' },
    { question: 'synchronized 和 ReentrantLock 有什么区别？', answer: '两者都可提供互斥与内存可见性。synchronized 语法简单，支持自动释放和重入，适合常见临界区；ReentrantLock 提供可中断获取、限时尝试、公平策略和多个 Condition 等能力，但必须在 finally 中 unlock。不能笼统说显式锁一定更快，现代 JVM 会优化内置锁，选择依据应是所需语义和可维护性。' },
    { question: 'CAS 是什么？ABA 问题怎么处理？', answer: 'CAS（Compare-And-Set）比较内存值是否仍等于预期值，若相等则原子替换，适合实现无锁更新和 Atomic 类。它可能在高竞争下反复自旋，也会遇到 ABA：值从 A 变 B 再变回 A，CAS 误以为期间没有变化。可用 AtomicStampedReference/带版本号状态解决；复杂不变量优先考虑锁，避免无谓自旋。' },
    { question: 'AQS 是什么？它如何支撑锁和同步器？', answer: 'AQS（AbstractQueuedSynchronizer）是 Java 并发包中构建锁和同步器的框架。它维护同步状态和等待线程队列，竞争失败的线程可排队等待，释放时唤醒后继；独占与共享模式适用于不同同步语义。ReentrantLock、Semaphore、CountDownLatch 等基于类似机制实现。面试需要说明其作用与排队思想，不必误称所有同步工具都完全依赖同一队列路径。' },
    { question: 'ThreadLocal 的用途和内存泄漏风险是什么？', answer: 'ThreadLocal 给每个线程关联一份独立值，常用于请求上下文、MDC 或非线程安全对象隔离。线程池线程会长期复用，如果任务结束不调用 remove，旧值可能被后续请求读到；ThreadLocalMap 的 key 弱引用并不能立即释放 value。应在 try/finally 中清理，异步线程和 CompletableFuture 还要显式传递或重建上下文。' },
    { question: '为什么生产代码通常使用线程池而不是每个请求新建线程？', answer: '创建线程有栈内存、调度和上下文切换成本；无限创建可能耗尽内存、线程句柄或操作系统资源。线程池复用工作线程，并通过并发数、队列和拒绝策略形成资源边界与背压。但线程池不能无限堆积任务，也不能让 CPU、数据库连接和下游请求被线程数量掩盖。' },
    { question: 'ThreadPoolExecutor 的核心参数有哪些？', answer: '七个核心参数是 corePoolSize、maximumPoolSize、keepAliveTime、TimeUnit、workQueue、ThreadFactory、RejectedExecutionHandler。任务到来时通常先补足核心线程，再入队；队列满后才扩到最大线程，仍无法接收时执行拒绝策略。参数之间相互影响，例如无界队列会使 maximumPoolSize 基本不起扩容作用，并可能积压到内存耗尽。' },
    { question: '线程池的任务队列和拒绝策略怎么选？', answer: '有界 ArrayBlockingQueue 能限制积压并形成背压；无界 LinkedBlockingQueue 看似少拒绝，实际可能无限增长延迟和内存。SynchronousQueue 不存任务，适合直接移交并快速扩线程但必须设最大值。AbortPolicy 明确抛拒绝异常，调用方可返回繁忙/降级；CallerRunsPolicy 用调用线程执行以减速上游，但可能把 HTTP 线程拖慢且关闭状态下任务会被丢弃，必须理解后再用。Discard 类策略只适合明确允许丢弃的非关键任务。' },
    { question: '线程池大小如何估算？CPU 密集和 IO 密集有什么差别？', answer: 'CPU 密集任务线程数通常接近可用 CPU 核数，过多只增加上下文切换；IO 密集任务等待时间较多，可适当增加并发，但上限受数据库连接、远程服务容量、内存和延迟预算限制。常见经验公式只能作为压测起点，不是生产结论。要区分每个任务占用的 CPU、等待比例和外部并发配额，再通过吞吐、P95/P99、队列等待时间和拒绝率调整。' },
    { question: '如何监控和调优线程池？', answer: '至少监控 activeCount、poolSize、最大线程数、队列容量/深度、任务完成数、拒绝数、任务执行时长和排队时长，并关联下游连接池与请求延迟。先判断是线程不足还是下游慢：队列持续增长而 DB 连接已满时加线程会更糟。通过容量压测调节有界队列和最大并发，设置告警阈值、超时、降级和扩容/限流动作，并验证关闭时未完成任务的处理。' },
    { question: 'CompletableFuture 有哪些常见坑？', answer: '默认 async 方法可能使用 ForkJoinPool.commonPool，它是进程级共享池，不适合阻塞式数据库或 HTTP 调用；应传入按用途隔离、容量受控的 executor。thenApply 与 thenCompose 的区别在于后者可扁平化异步阶段；多个独立任务可 allOf 后汇总。异常要用 exceptionally/handle 等显式处理，并为整个链设置超时和取消策略，避免只在最末尾丢失异常。' },
    { question: '如何定位死锁并避免？', answer: '死锁通常需要互斥、持有并等待、不可抢占和循环等待同时成立。避免方法包括统一资源加锁顺序、缩小锁范围、避免持锁执行网络/数据库慢操作、使用 tryLock 限时和减少嵌套锁。出现问题可用 jstack 或 JFR 查看线程状态和锁拥有者，线程转储中 JVM 能识别的 Java 死锁会有报告；修复后用并发测试覆盖竞争路径。' },
    { question: '线程池和数据库连接池如何配合？', answer: '同时运行的数据库任务数不应长期远超连接池可用连接数，否则工作线程大量阻塞占位，队列延迟进一步增加。要为读写、慢任务和不同下游设置隔离池或 semaphore 配额，明确连接获取超时和任务 deadline。通过统一容量预算限制“线程池并发 × 每任务连接数”，并在压测中验证数据库 CPU、锁等待与连接使用率。' },
  ],
  rbac: [
    { question: 'RBAC 是什么？核心数据关系怎么设计？', answer: 'RBAC（基于角色的访问控制）把权限授予角色，再把角色分配给用户，常见模型为 user、role、permission 以及 user_role、role_permission 两张关联表。用户请求时，系统从角色关系计算出权限码，例如 form:read、form:update。它降低了逐用户分配权限的维护成本，也便于审计。角色是授权集合，不应直接替代资源级数据权限判断。' },
    { question: '认证和授权有什么区别？', answer: '认证回答“你是谁”，例如校验用户名密码或 JWT；授权回答“你能做什么”，例如检查 form:delete 权限。认证成功不代表有权访问所有资源。Spring Security 中认证结果放在 SecurityContext，方法级授权可由 @PreAuthorize 完成；数据所有权和租户范围还要在业务查询中继续校验。' },
    { question: '为什么不能只在前端隐藏无权限按钮？', answer: '浏览器代码和请求都可被用户修改，隐藏按钮只是改善体验，不构成安全边界。攻击者可以直接构造 HTTP 请求调用接口。后端必须在每个受保护的 API 上执行认证与权限检查，并检查请求对象是否属于当前用户；拒绝访问应返回 401 或 403。' },
    { question: '角色权限变更后如何让它及时生效？', answer: '可以每次请求从权威存储加载权限，或使用带短 TTL 的权限缓存并在变更时主动失效/广播。把权限长期写进 JWT 会导致角色撤销前旧令牌仍携带旧权限，除非令牌短时有效或校验版本/黑名单。选择时需要平衡数据库负载、撤权时效和系统复杂度。' },
    { question: '403 和 401 分别代表什么？', answer: '401 表示请求没有有效身份凭证，例如缺失、过期或无效 Token；客户端通常需要重新认证。403 表示身份已识别，但该身份没有访问资源的权限。实际系统还要避免通过不同错误信息泄露资源是否存在，并为前端统一响应格式和审计日志。' },
  ],
  auth: [
    { question: 'JWT 的结构和验证过程是什么？', answer: 'JWT 通常由 Header、Payload、Signature 三部分以 Base64URL 编码并用点号连接。签名用于检测内容是否被篡改，不会加密 Payload；因此不能把密码、密钥等敏感数据放入声明。服务端校验签名算法、签发者、受众、过期时间等，再识别 subject。密钥应安全管理并支持轮换。' },
    { question: 'JWT 和服务端 Session 有什么取舍？', answer: 'Session 将状态保存在服务端，便于即时失效，但集群需要共享存储或粘性会话。JWT 可由多个服务本地验签，便于横向扩展，但签发后难以即时撤销，权限也可能在过期前陈旧。两者都需要 HTTPS、安全的 Cookie/令牌存储、过期策略和防重放措施，不能只凭“无状态”就断言 JWT 更安全。' },
    { question: 'OAuth 2.0 是认证协议吗？授权码 + PKCE 解决什么问题？', answer: 'OAuth 2.0 主要定义授权委托；用户身份认证通常由 OpenID Connect 在其上增加 ID Token 和标准身份信息。授权码流程让浏览器经授权服务器登录，应用后端用 code 换令牌；PKCE 为每次授权生成 verifier/challenge，降低授权码被截获后被他人兑换的风险。还要校验 state、redirect URI、issuer 和 audience。' },
    { question: 'Access Token 和 Refresh Token 如何管理？', answer: 'Access Token 生命周期较短，用来访问资源；Refresh Token 生命周期较长，只发送给授权服务器以轮换新的令牌。Refresh Token 应有轮换、重用检测、撤销和安全存储机制；浏览器应用要谨慎选择 HttpOnly Secure SameSite Cookie，并考虑 CSRF。发生泄漏时应能撤销令牌族，而不是只依赖很长的过期时间。' },
    { question: '密码为什么要用 BCrypt 等慢哈希，而不是加密或 SHA-256？', answer: '密码验证需要不可逆的专用密码哈希，例如 BCrypt、scrypt 或 Argon2，并为每个密码加入随机 salt。普通 SHA-256 计算过快，攻击者可高速离线尝试；加密则需要可解密密钥，密钥泄漏会暴露所有密码。工作因子应结合服务器性能设定，登录接口同时需要限速、错误信息统一和凭证保护。' },
  ],
  nacos: [
    { question: 'Nacos 在 Spring Cloud 微服务中承担什么角色？', answer: 'Nacos 可提供服务注册发现与配置管理。服务启动后注册实例及健康状态，调用方按服务名查询可用实例；配置中心按 Data ID、Group、Namespace 管理配置并可推送变更。它不是业务数据库，也不是所有远程配置都应放入其中的理由。注册发现和配置分别要考虑网络、权限、可用性及本地启动策略。' },
    { question: '服务如何注册和发现？', answer: '服务以 spring.application.name 注册到指定 Namespace/Group，并定期发送心跳或由健康检查报告状态。调用方通过服务名取得健康实例，再由 Spring Cloud LoadBalancer 选择实例发起请求。必须确保 IDEA 与 Docker 网络地址分别可达，端口映射和 advertised IP 正确；实例显示在线不等于业务接口一定健康。' },
    { question: 'Namespace、Group、Data ID 的作用是什么？', answer: 'Namespace 常用于环境或租户隔离，例如 dev、test、prod；Group 对配置或服务进一步分类；Data ID 标识一份具体配置文件，例如 form-service.yaml。客户端配置的 Namespace、Group、Data ID 和文件格式必须与控制台完全一致，否则会加载不到预期配置。环境隔离不是授权替代品，生产凭证仍需访问控制。' },
    { question: '为什么 Nacos 地址仍要写在本地配置中？', answer: '客户端必须先知道 Nacos 的网络地址、认证信息和必要的命名空间，才能连接并读取远程配置，因此 bootstrap 所需信息不能只存在 Nacos 自己里面。Spring Boot 可用 spring.config.import 指明远程配置，同时以环境变量提供地址和密钥。optional 只表示远程配置缺失时允许继续启动，不代表关键配置缺失也安全。' },
    { question: '配置动态刷新有哪些风险？', answer: '动态刷新可减少重启，但不是所有 Bean 或参数都能安全热更新。变更应经过版本管理、审批、灰度和回滚，并验证类型、范围及依赖关系；数据库连接池或线程池等资源变更可能需要重建对象。配置中心不可用时要有本地默认、缓存和告警策略，敏感值不能写入普通日志。' },
  ],
  gateway: [
    { question: '微服务网关解决什么问题？', answer: 'Gateway 提供统一外部入口，集中处理路由、跨域、请求追踪、认证前置检查、限流和协议转换等边缘职责。业务授权和领域规则仍应由拥有数据的服务执行，避免只在网关鉴权造成内部调用绕过。网关也是关键基础设施，要做水平扩展、超时、健康检查和容量保护。' },
    { question: 'Spring Cloud Gateway 的 Route、Predicate、Filter 是什么？', answer: 'Route 描述目标服务 URI 和处理规则；Predicate 根据路径、方法、Header 等判断请求是否匹配；Filter 在转发前后修改请求/响应或执行通用逻辑。路由通常通过 lb://service-name 接入 LoadBalancer 与注册中心。配置路由时要明确优先级、Path 前缀处理、超时及错误映射。' },
    { question: 'Gateway 如何把请求转发到 Nacos 注册的多实例服务？', answer: '路由使用 lb://服务名，Gateway 的 LoadBalancer 根据发现客户端取得健康实例并选择一个目标。服务名必须与注册名一致，Gateway 需要相关 Discovery/LoadBalancer 依赖。排查时分别看路由匹配、Nacos 实例健康、网络连通、目标服务端口和下游响应，不能只看 Gateway 启动成功。' },
    { question: '为什么不能把所有安全逻辑都放在网关？', answer: '内部调用可能绕过网关，且只有业务服务最了解资源归属、租户范围和操作规则。网关适合边界认证、粗粒度限流与统一头处理；服务端仍要验证身份上下文、权限与对象级访问控制。服务间身份要采用可信的服务凭证或 mTLS，不能盲信客户端自带的用户头。' },
    { question: '网关如何处理超时和限流？', answer: '为连接和响应配置有界超时，避免请求无限占用连接；结合令牌桶等策略按用户、IP 或路由限流，并对下游故障进行隔离。限流需要清晰的 429 响应与 Retry-After 策略；重试必须谨慎，非幂等请求可能重复执行。网关还应输出 trace ID、指标和下游错误率。' },
  ],
  openfeign: [
    { question: 'OpenFeign 是什么？怎样通过服务名调用另一个微服务？', answer: 'OpenFeign 根据带有 Spring MVC 注解的 Java 接口生成 HTTP 客户端。用 @FeignClient(name="account-service") 指定逻辑服务名，调用方法描述路径、参数和请求头；LoadBalancer 再从 Nacos 获取实例并选择地址。调用契约需与服务 API 兼容，接口调用仍是网络请求，会超时、失败和重复。' },
    { question: 'Feign 调用需要配置哪些超时？', answer: '至少配置连接超时和读取/响应超时，并依据下游 SLA、调用链预算与业务接口特征设置。上游总超时应大于下游预算但小于用户请求允许时间，预留序列化和网络开销。还要限制并发、连接池和响应体大小，不能把超时设得极大来掩盖下游慢查询。' },
    { question: '微服务调用失败后能否自动重试？', answer: '只有在请求具备幂等性或带有幂等键时才适合重试。POST 交易若超时，客户端不知道服务端是否已经提交，直接重发可能重复扣款。对瞬时网络错误可采用有限次数、指数退避和抖动；熔断与限流用于防止故障扩散，fallback 要明确区分真实业务结果和降级结果。' },
    { question: 'Feign 接口和 DTO 应该放在哪？', answer: '可将稳定、精简的服务 API 契约放入单独版本化模块，或在调用方维护适配接口。不要把所有实体、Mapper 和内部服务实现塞进 common 模块，否则服务边界被共享模型耦合。DTO 属于网络契约，应做向后兼容、字段校验和版本演进。' },
    { question: '跨服务调用如何传播 Trace ID 和用户上下文？', answer: '在入口生成或校验 Trace ID，并通过受控的 Feign 拦截器传递追踪头，使日志和链路系统关联调用。用户身份上下文应采用签名令牌或可信内部凭证传递，不能任意相信外部传来的 userId。敏感头要白名单转发并脱敏，线程池异步执行时还需显式传播上下文。' },
  ],
  mysql: [
    { question: 'InnoDB 索引为什么通常使用 B+ 树？', answer: 'B+ 树节点可容纳多个键，树高较低；范围数据按叶子节点顺序连接，适合范围扫描和排序。聚簇索引叶子保存整行数据，二级索引叶子保存索引列和主键，回表时再用主键取整行。索引会增加写入和存储成本，因此要依据查询计划与真实负载选择。' },
    { question: '联合索引的最左前缀原则是什么？', answer: '联合索引按定义列顺序组织，例如 (status, created_at, id) 通常可支持从 status 开始的前缀条件和对应排序。跳过前导列时，传统索引查找往往无法充分利用该索引；范围条件之后列的筛选能力也可能受限。最终要用 EXPLAIN/EXPLAIN ANALYZE 确认访问类型、扫描行数、排序与回表情况。' },
    { question: 'InnoDB 的事务隔离级别和 MVCC 是什么？', answer: 'InnoDB 支持读未提交、读已提交、可重复读和串行化。MVCC 通过隐藏事务版本信息和 undo log 构造一致性读视图，使普通快照读在一定隔离语义下不必加行锁；锁定读和写仍可能使用记录锁、间隙锁等。不同隔离级别下快照建立时机与幻读处理有差异，不能把 MVCC 说成完全没有锁。' },
    { question: '如何分析并优化慢 SQL？', answer: '先从慢查询日志、APM 和业务请求确认 SQL 与参数，再用 EXPLAIN ANALYZE 查看执行计划、实际扫描行、连接顺序、临时表和排序。检查谓词是否可用索引、联合索引顺序、隐式类型转换、返回列数量和分页深度。优化后用接近生产数据分布的负载验证结果，并考虑索引写入成本和锁竞争。' },
    { question: 'offset 分页为什么会越来越慢？深分页怎么做？', answer: 'LIMIT offset,size 通常仍需扫描并丢弃前面的 offset 行，页数越深成本越高，而且并发写入时不同页可能重复或遗漏。可对浅分页使用合理索引；深分页用基于唯一排序键的 seek/keyset 方式，例如 where id < lastId order by id desc limit N。需要任意跳页时要评估业务需求，不能无边界地允许超大 offset。' },
    { question: '数据库逻辑删除有哪些优缺点？', answer: '逻辑删除保留历史记录、便于恢复和审计，但会让查询都依赖删除标记、唯一约束及索引设计更复杂，也不是数据合规删除。应统一封装过滤条件，限制唯一键冲突并明确恢复流程；需要真正删除的个人数据应按保留策略执行物理擦除或匿名化。选择要按业务审计与数据生命周期决定。' },
  ],
  redis: [
    { question: 'RDB 和 AOF 持久化有什么区别？', answer: 'RDB 是某一时刻的数据快照，文件紧凑、恢复较快，但快照间的数据可能丢失；AOF 记录写命令，通常能提供更细的恢复点，但文件更大、重写和恢复成本不同。AOF everysec 常见情况下最多可能丢失约一秒写入，实际要看故障和 fsync。二者可组合使用，持久化不能替代备份和恢复演练。' },
    { question: 'Redis 主从复制和 Sentinel 分别做什么？', answer: '主从复制把数据异步复制到副本，可用于读取扩展和故障切换候选，但副本可能落后，单独的主从不会自动完成可靠选主。Sentinel 监控主从、判断主观/客观下线、选出新主并通知客户端。复制与故障转移不是强一致共识，已确认写入仍可能因异步复制而丢失。' },
    { question: 'Sentinel 和 Redis Cluster 有什么区别？', answer: 'Sentinel 面向非分片主从架构的监控与自动故障转移，数据仍主要由一个主节点负责；Cluster 把键空间分片到多个主节点，并提供分片感知客户端和分片级故障转移。Cluster 提升容量扩展能力，但带来跨槽限制、客户端重定向和运维复杂度。选择基于容量与吞吐需求，不是部署 Redis 就必须上 Cluster。' },
    { question: '缓存和数据库的数据不一致如何处理？', answer: '常见 Cache Aside 写法是先提交数据库，再删除缓存；删除失败要有重试、消息补偿或定期校准。先更新缓存再更新数据库可能把未提交数据暴露出去；双写两边也不具备原子性。应明确数据权威源、允许的陈旧窗口、并发写覆盖策略和失败补偿，资金库存等强一致操作不依赖缓存作为最终账本。' },
    { question: 'Redis 内存淘汰策略和过期时间有什么关系？', answer: '过期时间决定数据何时失效，淘汰策略在达到 maxmemory 时决定移除哪些键。volatile 策略只从设置 TTL 的键中淘汰，allkeys 策略可从所有键中淘汰；LRU/LFU 是近似策略。业务要监控内存、淘汰数和命中率，并避免把需要永久保留的数据与可淘汰缓存混放而不设策略。' },
  ],
  seckill: [
    { question: '高并发秒杀为什么需要 Redis 闸门和消息队列？', answer: '大量库存写同时到达会争抢 MySQL 连接池和热点行。RabbitMQ 持久队列承担突发流量缓冲，Redis Lua Sorted Set 闸门以有租约的令牌限制集群内同时运行的库存事务数；消费者拿到令牌后才处理数据库事务。闸门控制并发而不是商品库存，权威库存仍由 MySQL 条件更新和行锁保证。' },
    { question: '如何保证多商品订单不超卖？', answer: '库存消费者在一个 MySQL 本地事务中按 productId 固定顺序锁定所有库存行、先检查全部可售数，再做条件预留并插入 reservation 记录；任何 SKU 不足时整单不改库存。Redis 闸门只保护并发，不能替代 MySQL 事务。' },
    { question: '用户重复点击或网络重试如何避免重复下单？', answer: '为每次业务请求生成幂等键或用活动 ID + 用户 ID 建立数据库唯一约束。Redis 可先做快速一人一单拦截，但数据库唯一索引必须作为持久兜底；消费者通过订单状态 CAS 或 eventId 去重，防止 MQ 重投造成重复处理。重复请求应返回原有订单状态，而不是再扣一次库存。' },
    { question: 'Outbox 发布或库存消费失败怎么办？', answer: '业务行和 Outbox 同事务提交，Relay 会重试直到 Publisher Confirm；Confirm 与标记已发布之间崩溃可能重复，所以消费端使用 eventId 去重。库存消费者失败先有限退避重试，之后进 DLQ 并告警；修复后按原 eventId 重放。Redis 闸门使用带过期时间的租约，进程退出后过期令牌自动清理，不改变库存账本。' },
    { question: '秒杀系统如何削峰并保护下游？', answer: 'RabbitMQ 持久队列缓冲请求，消费线程池并发和 Redis Lua 跨实例令牌上限控制库存写入速度；队列深度、最老消息年龄、Outbox 积压、Redis 可用性、DB 连接池和 DLQ 都要监控。超出可承载容量时需通过队列容量策略和网关限流明确拒绝，不能无限堆积。' },
  ],
  mq: [
    { question: 'RabbitMQ 如何尽量避免消息丢失？', answer: '生产端使用持久化交换机/队列和持久消息，并启用 Publisher Confirm 检测 Broker 是否确认接收；路由失败用 Return 或 mandatory 处理。消费者关闭自动确认，业务处理和本地事务成功后再 ACK；异常时按策略重试或拒绝进入 DLQ。端到端可靠性还需业务 outbox、监控和对账，不能仅凭消息持久化就宣称绝不丢失。' },
    { question: '为什么消息系统通常是至少一次投递？如何实现幂等消费？', answer: '生产者可能因确认丢失重发，Broker 也可能在消费者 ACK 前重投，因此同一消息有机会被处理多次。为事件分配唯一 eventId，消费者在业务事务中插入消费记录或对业务状态做条件更新；处理成功后提交事务再 ACK。唯一约束是并发去重的重要保护，不能只在 JVM 内存维护一个集合。' },
    { question: 'Transactional Outbox 解决什么问题？', answer: '直接在数据库提交业务后再发 MQ 会遇到数据库成功但消息发送失败的双写窗口；先发消息再提交又可能发布未提交业务。Outbox 把业务变更与待发布事件写在同一个本地数据库事务中，后台 Relay 再可靠投递。Relay 可能重复发，因此消费者仍需幂等；还要监控积压和处理毒消息。' },
    { question: '消息顺序如何保证？', answer: '先定义业务需要的顺序范围，通常只需同一订单/账户/聚合键有序，而非全局有序。将相同 key 路由到同一队列或分区，并确保消费者对该 key 串行处理；多消费者、重试和死信可能改变可观察顺序。事件可带 aggregate version，消费者拒绝过旧版本并检测缺失版本。' },
    { question: '重试、死信队列和延迟重试如何设计？', answer: '对短暂错误采用有限次数的退避重试，避免立即循环占满消费者；不可恢复的校验错误应直接进入人工可见的死信队列。DLQ 需要保存错误原因、原始事件 ID 和时间，提供告警、排查与经过权限审计的重放流程。毒消息不能无限重试，重放前要确认幂等和数据修复方案。' },
  ],
  transactions: [
    { question: '本地事务能否保证 MySQL 和 RabbitMQ 同时成功？', answer: 'Spring @Transactional 通常只管理一个事务资源，不能自动把 MySQL 与 RabbitMQ 变成原子提交。数据库提交成功而消息发送失败会产生双写不一致。可用 Transactional Outbox 在数据库同一事务中保存事件，再异步投递；消费端幂等，失败可重试并对账。分布式事务协议需明确协调者和可用性代价，不能把本地事务边界误认为跨系统事务。' },
    { question: '什么是最终一致性？它能否用于所有资金业务？', answer: '最终一致性允许相关副本短时间不一致，并通过重试、事件处理和补偿在限定条件下趋于一致。资金主账扣款必须在权威账户数据库的事务中严格约束；异步余额投影或通知可以最终一致。跨机构清算仍需账本、幂等指令、状态机、补偿和日终对账，不能用最终一致性掩盖资金差额。' },
    { question: '转账如何保证余额一致和不超扣？', answer: '在数据库事务中先校验并条件扣款，例如 UPDATE account SET balance=balance-? WHERE id=? AND balance>=?，再检查影响行数；然后给收款账户入账、写不可变流水并更新转账状态。对账户按稳定顺序加锁可降低死锁概率，金额使用 DECIMAL/整数最小货币单位。失败时整个本地事务回滚，定期用流水对账。' },
    { question: '幂等键如何防止重复交易？', answer: '客户端为一次逻辑操作生成幂等键，服务端在数据库保存该键及请求摘要，并建立唯一约束。首次请求创建处理中记录并执行交易；相同键相同参数返回原结果，相同键不同参数返回冲突。超时重试必须能查询原结果，不能因为第一次响应丢失而再创建一笔交易。' },
    { question: 'Saga 和 Outbox 分别解决什么问题？', answer: 'Outbox 解决单服务内数据库提交与事件发布之间的可靠衔接；Saga 编排多个服务的本地事务，并在后续步骤失败时执行业务补偿。补偿不是数据库回滚，可能有时效、部分成功或人工介入，步骤需幂等且状态可恢复。选择上优先缩小事务边界、明确资金权威服务，再评估是否需要 Saga。' },
  ],
  'cache-defense': [
    { question: '缓存穿透、击穿、雪崩分别是什么？', answer: '穿透是请求不存在的数据，缓存永远 miss 并持续查库；击穿是单个热点 key 过期导致大量并发同时回源；雪崩是大量 key 集中过期或缓存集群故障导致大量请求打向数据库。三者表现都可能是 DB 压力升高，但触发机制不同，处理也不同。' },
    { question: '缓存穿透如何防护？布隆过滤器有什么局限？', answer: '先做输入校验，对合法但不存在的 ID 缓存短 TTL 空值，并设置查询限流。布隆过滤器可快速判断一定不存在的键，但有假阳性、不能直接删除单元素等特性；数据新增时要同步维护或重建，避免过滤器漏记导致真实数据被误拒。它适合高基数读多场景，不是唯一防护。' },
    { question: '缓存击穿如何处理？互斥锁有什么注意点？', answer: '可用 Redis SET NX PX 互斥重建：拿锁者再次检查缓存、回源后写缓存，其他请求短暂等待或快速降级。锁值需是唯一 token，释放时用 Lua 比较 token 后删除，避免删掉他人锁；锁 TTL 应大于正常重建时间并处理超时。还可用逻辑过期让旧值短暂服务并异步刷新，需明确容忍陈旧度。' },
    { question: '缓存雪崩如何防护？', answer: '对 TTL 加随机抖动，避免同批键集中失效；对热点数据预热、设置本地多级缓存，并配置限流、熔断和线程池隔离。Redis 高可用降低基础设施故障概率，但故障时仍要保护 MySQL 并明确降级。不能只加更多 Redis 节点而不控制回源和请求并发。' },
    { question: '缓存与数据库一致性常见策略是什么？', answer: 'Cache Aside 通常先读缓存，miss 回源数据库并写缓存；写入时先提交 DB，再删除缓存。删除失败可以通过重试事件、延迟重试或 CDC 修复；并发写还可能出现旧查询晚写缓存的问题，需要版本、双删或一致性更强的方案。先定义允许的陈旧窗口和权威数据源，再按业务复杂度选择。' },
  ],
  elasticsearch: [
    { question: 'Elasticsearch 为什么适合全文搜索？倒排索引是什么？', answer: '倒排索引将词项映射到包含该词项的文档集合，查询词项时无需扫描所有文档文本。分析器先对文本做字符过滤、分词和词项处理，再建立索引；相关度评分综合词频、逆文档频率和字段长度等因素。倒排索引适合搜索读取，但写入后可见性有 refresh 延迟。' },
    { question: 'text 和 keyword 类型如何选择？', answer: 'text 会经过 analyzer 分词，适用于自然语言全文检索；keyword 保留完整值，适用于精确过滤、聚合、排序和标识符。需要同一字段两种用法时可设置 multi-fields，如 title 与 title.keyword。mapping 应提前设计，ES 不适合对大规模 text 字段直接做 fielddata 聚合。' },
    { question: 'MySQL 和 Elasticsearch 如何保持数据同步？', answer: 'ES 通常作为 MySQL 的可重建搜索读模型，不应参与事务主账。可靠方案可用 Transactional Outbox/CDC 传递变更，消费者按文档 ID 幂等 upsert/delete，并监控积压、失败和版本；定期全量或抽样对账。也要提供从 MySQL 重建新索引并切换 alias 的恢复流程。' },
    { question: 'ES 深分页为什么贵？如何解决？', answer: 'from/size 深分页要求每个分片收集并排序前面大量候选，协调节点合并后再丢弃 offset 部分，成本随深度增长。scroll 适合批量遍历但不适合普通交互翻页；search_after 使用上一页排序值继续，并配稳定唯一 tie-breaker，需固定查询，要求一致快照时用 PIT。' },
    { question: '分片和副本如何规划？', answer: '主分片决定数据分布和并行能力，副本提供冗余与读取扩展；分片数过多会增加集群元数据、文件句柄和搜索协调开销，过少则限制扩展与并行。规划要看数据量、增长率、节点数量、单分片大小和恢复时间，并用真实查询压测。副本不是备份，仍需快照。' },
  ],
  logging: [
    { question: '应用日志、审计日志和指标有什么区别？', answer: '应用日志描述程序运行事件及错误上下文；审计日志记录谁在何时对什么资源执行了什么操作及结果，要求访问控制和防篡改；指标是可聚合的数值时间序列，用于趋势与告警。分布式追踪记录一次请求跨服务的调用链。四者互补，不能把所有诊断都写成高基数字符串日志。' },
    { question: '结构化日志和 Trace ID 为什么重要？', answer: '结构化日志把时间、级别、服务、traceId、用户/业务标识等作为字段输出，便于检索和聚合。入口生成唯一 Trace ID 并通过 HTTP/Feign/MQ 传播，可把一次请求在多个服务中的日志关联起来。MDC 等线程上下文要在异步线程正确传播并在 finally 清理，避免线程复用造成串号。' },
    { question: '如何处理日志中的敏感数据？', answer: '不要记录密码、Access Token、完整身份证号、银行卡号或密钥；必要时做脱敏、截断或使用不可逆关联标识。限制日志平台角色权限、传输与存储加密、设置保留周期和访问审计。异常日志也可能包含请求体和 SQL 参数，要配置过滤规则并定期检查。' },
    { question: '日志级别和告警如何设计？', answer: 'ERROR 表示当前操作失败且需要关注，WARN 表示异常但系统仍能处理，INFO 记录关键业务状态，DEBUG 用于短期诊断。告警应基于错误率、延迟、队列积压、GC 停顿等 SLI/SLO，而不是每条错误都发送通知。聚合重复告警并保留 trace 和业务上下文，避免日志风暴。' },
    { question: '日志采集系统故障时，应用要同步等待写日志吗？', answer: '生产通常写 stdout 或本地有界缓冲，由采集器异步转发，避免业务请求同步依赖远端日志系统。异步队列必须有容量与丢弃策略，防止日志高峰耗尽堆；关键审计事件应写入可靠审计存储或事务 outbox，而不只依赖普通调试日志。还要监控采集延迟和丢弃数量。' },
  ],
  deploy: [
    { question: 'Docker 镜像、容器和 Compose 各是什么？', answer: '镜像是可复用的只读应用模板；容器是镜像运行后的隔离进程和文件系统视图；Compose 用声明式 YAML 在一台主机上编排多个容器、网络、卷和配置，适合本机开发或较简单的单机环境。生产多节点调度、弹性和自愈通常由 Kubernetes 等平台负责。' },
    { question: 'Kubernetes Deployment、Service、Ingress 分别做什么？', answer: 'Deployment 声明期望副本数和滚动发布策略，由控制器创建/替换 Pod；Service 为一组匹配标签的 Pod 提供稳定集群内地址；Ingress 或 Gateway API 管理集群外 HTTP/HTTPS 路由。它们分别处理工作负载管理、服务发现和边缘入口，配置 selector、端口和网络策略时必须匹配。' },
    { question: 'readiness、liveness、startup probe 有什么区别？', answer: 'readiness 判断实例是否可接收流量，不就绪时从 Service 后端摘除；liveness 判断进程是否失去自我恢复能力，连续失败会重启容器；startup probe 给启动慢的应用足够时间，成功前可抑制其他探针。探针应检查合适范围，不能因短暂下游依赖故障让所有实例同时重启。' },
    { question: 'ConfigMap 和 Secret 有什么区别？Secret 就一定安全了吗？', answer: 'ConfigMap 用于非敏感配置，Secret 用于凭证等敏感配置并由 Kubernetes 单独管理，但 Secret 默认编码不等于加密。生产还要启用静态加密、RBAC 最小权限、外部密钥管理、轮换和审计，避免把 Secret 写入镜像、Git 或命令行日志。应用应从环境或挂载文件读取配置。' },
    { question: 'Kubernetes requests/limits 如何影响 JVM？', answer: 'requests 参与调度与资源保障，limits 限制容器可用资源。JVM 需要识别容器内存限制，并为堆外的线程栈、Metaspace、直接内存、JIT 和本地库留余量；把 -Xmx 设成 limit 会导致容器先 OOMKilled。要结合 RSS、GC 日志、容器 OOM 事件和负载压测设置比例。' },
    { question: '滚动发布失败如何回滚？', answer: '先通过 readiness 确保新版本健康后接流量，配置 maxSurge/maxUnavailable 控制升级节奏，并监控错误率和延迟。发现异常应停止推进并回滚到已验证镜像；数据库变更采用向后兼容的 expand-migrate-contract，避免应用回滚后旧版本无法读取新 schema。发布与回滚都要有审计记录。' },
  ],
  'ai-rag': [
    { question: 'RAG 是什么？它和微调有什么区别？', answer: 'RAG（检索增强生成）在生成回答前先从外部知识源检索相关片段，再把片段和问题交给大模型生成答案。知识更新可通过更新索引完成，不必重新训练模型；微调主要改变模型参数行为，适合风格、格式或特定任务适配。RAG 不能保证检索正确，仍需评估召回、引用和幻觉。' },
    { question: 'RAG 知识库从文档到可检索经历哪些步骤？', answer: '常见链路包括接收与鉴权、格式/大小/恶意文件校验、解析文本和表格、清洗、按语义切分、附加来源和权限元数据、生成向量并写入索引。查询时执行问题改写/向量或混合检索、权限过滤、重排、阈值判断，再将有限上下文交给模型。每一步都应保存任务状态、版本和失败原因。' },
    { question: 'Chunk 如何切分？chunk 太大或太小有什么影响？', answer: 'chunk 应围绕段落、标题、表格行等语义边界，并控制在嵌入模型和生成上下文允许的 token 范围。太大容易混入无关信息、降低召回精度并占用上下文；太小会丢失定义和前后关系，增加碎片命中。可使用有限 overlap 保留跨段语义，再通过真实问答集调优 chunk 大小、重叠和召回数。' },
    { question: '向量检索、关键词检索和混合检索怎么选？', answer: '向量检索按语义相似度寻找表达不同但含义相近的内容；关键词/BM25 对专名、编号和精确词匹配更有优势。混合检索融合两类结果，可用 rank fusion 或统一重排，通常更稳健但需要权重和评测。还应按用户、文档、租户权限做检索过滤，不能只依赖模型忽略无权内容。' },
    { question: '知识库未命中时如何联网搜索并防止编造？', answer: '先用检索分数和证据质量判断是否达到阈值，未命中才调用允许的搜索服务；限制搜索域/超时/内容大小，抓取网页还要做 SSRF、防重定向攻击和来源校验。将搜索结果作为带 URL 与时间戳的证据交给模型，要求答案区分来源事实与推断。无可靠证据时明确表示未找到，不伪造来源。' },
    { question: '如何评估 RAG 质量？', answer: '将检索与生成分开评测：检索看 Recall@K、MRR/nDCG、权限过滤正确率；生成看 groundedness/faithfulness、答案正确性、引用是否支持结论、拒答质量和延迟/成本。建立覆盖常见问题、无答案问题和权限边界的标注集，按版本回归评测。单看模型主观“回答不错”不足以发现漏召回或越权。' },
  ],
};

export const backendLessons: Record<string, BackendLesson> = {
  concurrency: {
    title: 'Java 高并发、多线程与线程池优化',
    interviewQuestions: tutorialInterviewQuestions.concurrency,
    interviewSummary: '我理解的高并发，不是简单地把线程数调大，而是在有限 CPU、内存、数据库连接和下游容量下，稳定处理大量同时到来的请求。我的处理顺序通常是先通过压测、线程栈、JFR 和监控确认瓶颈，再根据任务是 CPU 密集还是 IO 等待选择并发模型。Java 多线程首先要保证共享状态的正确性：能不用共享就不用；简单标志使用 volatile，但计数这类复合操作要用原子类或锁；多个字段需要共同维持业务不变量时用合适的锁，并注意锁粒度、释放和死锁。在线程池方面，我会使用按业务隔离的有界线程池，明确 core/max、队列容量、线程命名、任务超时和拒绝策略。队列满时让系统显式背压或降级，而不是无限堆积；线程数以压测为准，同时受数据库连接池和下游限额约束。最后持续观察活跃线程、队列等待、拒绝数、任务耗时、CPU、GC 和下游延迟，避免只看线程数。涉及交易或消息消费时，还要用幂等和状态机处理超时重试与重复执行。这样才能同时回答正确性、吞吐、延迟和故障保护，而不是只给出一个线程池参数公式。',
    summary: '从 Java 内存模型与线程安全讲到锁、原子类、线程池参数、拒绝策略和生产调优；附 16 道完整面试问答与一段可直接串讲的面试回答。',
    steps: [
      '先区分并发与并行：并发是多个任务在同一时间段推进，并行是多个任务在多个执行单元上同时运行；服务吞吐不只由线程数量决定。',
      '分析线程安全时先找共享可变状态和业务不变量，再选择无共享、不可变、并发容器、原子变量或锁；volatile 只解决可见性/有序性，不提供复合操作原子性。',
      '使用线程池控制线程创建成本和并发边界。理解七个参数与任务提交顺序：核心线程 → 队列 → 最大线程 → 拒绝策略。',
      '队列必须有界并结合超时、限流和拒绝后的业务处理；不同类型任务隔离线程池，避免慢任务占满关键业务线程。',
      'CPU 密集和 IO 密集采用不同的初始并发估算，公式只作为压测起点；数据库连接、下游配额、CPU 和内存共同决定最大并发。',
      'CompletableFuture 的阻塞任务要显式传入专用 Executor，处理异常、超时与取消；不要让阻塞 IO 占用公共 ForkJoinPool。',
      '通过 JMX/Micrometer/线程池监控观察活跃线程、队列、拒绝数、排队延迟和执行时间；结合 JFR、jstack 与下游指标定位瓶颈。',
    ],
    configTitle: '有界业务线程池：任务流转与容量边界',
    config: `任务提交顺序（ThreadPoolExecutor 常见行为）：\n1. 工作线程数 < corePoolSize：创建核心线程处理任务\n2. 否则尝试放入 workQueue\n3. 队列已满：创建线程直到 maximumPoolSize\n4. 线程已到上限且队列已满：执行拒绝策略\n\n生产边界：\n- 使用有界队列限制任务积压和等待时间\n- 按任务类型拆分线程池，隔离慢依赖\n- 线程数受 CPU、数据库连接、下游限额和延迟 SLO 约束\n- 通过压测调整参数，不将经验公式当作最终配置\n- 关闭时定义等待、取消和未完成任务处理方式`,
    codeTitle: '真实后端配置：ConcurrencyExecutorConfig.java',
    code: `package com.learning.cloud.config;\n\nimport java.util.concurrent.ThreadPoolExecutor;\nimport org.springframework.context.annotation.Bean;\nimport org.springframework.context.annotation.Configuration;\nimport org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;\n\n@Configuration\npublic class ConcurrencyExecutorConfig {\n  @Bean("businessExecutor")\n  public ThreadPoolTaskExecutor businessExecutor() {\n    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();\n    executor.setCorePoolSize(8);\n    executor.setMaxPoolSize(16);\n    executor.setQueueCapacity(500);\n    executor.setKeepAliveSeconds(60);\n    executor.setThreadNamePrefix("business-");\n    executor.setRejectedExecutionHandler(\n        new ThreadPoolExecutor.AbortPolicy());\n    executor.setWaitForTasksToCompleteOnShutdown(true);\n    executor.setAwaitTerminationSeconds(30);\n    return executor;\n  }\n}`,
    extraTitle: '独立 IO 任务的异步编排：显式 Executor、超时与异常处理',
    extraCode: `CompletableFuture<Product> product = CompletableFuture.supplyAsync(\n    () -> productClient.getProduct(id), businessExecutor);\nCompletableFuture<Inventory> inventory = CompletableFuture.supplyAsync(\n    () -> inventoryClient.getInventory(id), businessExecutor);\n\nCompletableFuture<ProductView> result = product\n    .thenCombine(inventory, ProductView::from)\n    .orTimeout(800, TimeUnit.MILLISECONDS)\n    .whenComplete((value, error) -> {\n      if (error != null) log.warn("并行读取商品视图失败", error);\n    });\n\n// 两个读取必须相互独立才可以并行；阻塞任务使用专用有界池。\n// 交易写操作超时后不可盲目重试，先用幂等键确认执行结果。`,
    notes: [
      'ThreadPoolExecutor 的典型提交顺序是核心线程 → 入队 → 扩到最大线程 → 拒绝；无界队列可能让 maximumPoolSize 不起作用并无限积压。',
      'CallerRunsPolicy 会让提交线程执行任务，能形成背压，但可能拖慢 HTTP 请求线程；关闭状态下也不会执行任务。AbortPolicy 需要调用方捕获拒绝异常并明确降级。',
      'CPU 密集/IO 密集线程数公式只能作为压测起点；等待比例、数据库连接池、远程限额、容器 CPU quota 和延迟 SLO 都会改变结果。',
      '线程池只限制单个进程的并发，不是多实例的全局限流；全局保护还需网关限流、消息消费并发控制或分布式配额。',
      'CompletableFuture 的 Async 方法未传 Executor 时可能使用公共 ForkJoinPool；阻塞式 HTTP/JDBC 应使用隔离的有界线程池。',
    ],
  },
  rbac: {
    title: 'RBAC 角色权限控制',
    interviewQuestions: tutorialInterviewQuestions.rbac,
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
    interviewQuestions: tutorialInterviewQuestions.auth,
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
    interviewQuestions: tutorialInterviewQuestions.nacos,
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
    interviewQuestions: tutorialInterviewQuestions.gateway,
    summary: 'Gateway 作为统一 HTTP 入口，根据路径把流量转发到注册中心中的服务，并集中处理跨服务的过滤逻辑。',
    steps: ['网关模块使用 spring-cloud-starter-gateway 与 Nacos Discovery 依赖。', '路由通过 lb://服务名 使用 Nacos 注册发现；本地容器网络也要能访问注册中心。', '认证、请求 ID、限流等放在 GlobalFilter；业务校验仍应由后端服务负责。'],
    configTitle: 'application.yml：按服务名配置路由',
    config: `server:\n  port: 8081\nspring:\n  cloud:\n    gateway:\n      server:\n        webflux:\n          routes:\n            - id: account-service\n              uri: lb://account-service\n              predicates:\n                - Path=/api/auth/**,/api/user/**,/api/users/**,/api/menu/**,/api/menus/**,/api/admin/rbac/**,/uploads/**\n            - id: form-service\n              uri: lb://form-service\n              predicates:\n                - Path=/api/forms/**\n            - id: product-service\n              uri: lb://product-service\n              predicates:\n                - Path=/api/store/products/**\n            - id: cart-service\n              uri: lb://cart-service\n              predicates:\n                - Path=/api/store/cart/**\n            - id: order-service\n              uri: lb://order-service\n              predicates:\n                - Path=/api/store/orders/**\n            - id: payment-service\n              uri: lb://payment-service\n              predicates:\n                - Path=/api/store/payments/**\n            - id: inventory-service\n              uri: lb://inventory-service\n              predicates:\n                - Path=/api/store/inventory/**`,
    codeTitle: 'TraceIdFilter.java：给请求补充追踪 ID',
    code: `@Component\nclass TraceIdFilter implements GlobalFilter, Ordered {\n  @Override\n  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {\n    String traceId = UUID.randomUUID().toString();\n    ServerWebExchange forwarded = exchange.mutate()\n      .request(exchange.getRequest().mutate()\n        .header("X-Trace-Id", traceId).build()).build();\n    return chain.filter(forwarded);\n  }\n  @Override public int getOrder() { return -1; }\n}`,
    notes: ['Gateway 基于 WebFlux，避免在过滤器中使用阻塞式 JDBC。', 'Cookie、Authorization 等敏感头需要明确转发策略，不要把所有请求头无差别记录到日志。'],
  },
  openfeign: {
    title: '服务调用与 OpenFeign',
    interviewQuestions: tutorialInterviewQuestions.openfeign,
    summary: '业务服务通过声明式客户端调用其他服务。OpenFeign 按服务名调用，Spring Cloud LoadBalancer 选择实例。',
    steps: ['把服务拆成独立 Spring Boot 模块；调用方只依赖对方定义的 API 契约。', '在启动类启用 Feign 扫描，并为客户端设置服务名和接口路径。', '配置连接/读取超时；重试和熔断应基于幂等性和业务容忍度启用。'],
    configTitle: 'application.yml：设置客户端超时',
    config: `spring:\n  cloud:\n    openfeign:\n      client:\n        config:\n          account-service:\n            connect-timeout: 3000\n            read-timeout: 3000\n            logger-level: basic`,
    codeTitle: '启动类与 Feign Client',
    code: `@SpringBootApplication\n@EnableFeignClients\nclass FormServiceApplication { }\n\n@FeignClient(name = "account-service")\ninterface AccountRbacClient {\n  @GetMapping("/internal/rbac/authorities")\n  List<String> authorities(\n      @RequestParam("username") String username,\n      @RequestHeader("X-Internal-Token") String internalToken,\n      @RequestHeader("X-Auth-Token-Fingerprint") String tokenFingerprint);\n}\n\n// JwtAuthFilter 验签后调用客户端，加载实时角色和权限。`,
    notes: ['跨服务传递 trace ID、登录身份等上下文时使用明确的请求头策略。', '共享 DTO 可放入小型 API 契约模块；不要把所有服务代码和数据库实体都抽成一个大 common 模块。'],
  },
  mysql: {
    title: 'MySQL 与分页 CRUD 接口',
    interviewQuestions: tutorialInterviewQuestions.mysql,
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
    interviewQuestions: tutorialInterviewQuestions.redis,
    summary: 'Redis 适用于缓存、短期状态和计数器。持久化、复制和哨兵分别解决数据恢复、读扩展/副本和故障转移。',
    steps: ['单机开发使用 AOF 持久化；生产按数据可恢复要求选择 AOF/RDB 策略并监控磁盘。', '主从复制本身不自动选主；Sentinel 监控主节点并在故障时完成主从切换。', '缓存要设计 TTL、穿透/击穿保护和失效策略；不要将 Redis 当作唯一业务数据库。'],
    configTitle: 'Spring Boot Redis 客户端配置',
    config: `spring:\n  data:\n    redis:\n      host: \${REDIS_HOST:localhost}\n      port: \${REDIS_PORT:6379}\n      password: \${REDIS_PASSWORD:}\n      timeout: 2s\n\n# redis.conf 常见持久化配置\nappendonly yes\nappendfsync everysec`,
    codeTitle: 'StringRedisTemplate 缓存示例',
    code: `@Service\nclass ProductCache {\n  private final StringRedisTemplate redis;\n  ProductCache(StringRedisTemplate redis) { this.redis = redis; }\n\n  void cacheName(long id, String name) {\n    redis.opsForValue().set("product:" + id, name, Duration.ofMinutes(10));\n  }\n\n  String findName(long id) {\n    return redis.opsForValue().get("product:" + id);\n  }\n}`,
    notes: ['Compose 启动 redis、一个 replica 和三个 Sentinel；inventory-service 在 Compose profile 下通过 Sentinel 自动发现主节点。', '本机 IDEA 默认仍连 localhost:6379；主从复制是异步的，故障切换期间需考虑少量已确认写入丢失的风险。', '本地验证可执行 docker exec spring-learning-redis-sentinel-1 redis-cli -p 26379 SENTINEL get-master-addr-by-name seckill-master。', '电商库存的权威数量保存在 inventory-service 的 MySQL；Redis 仅做跨实例有界并发闸门，不将库存真值存在 Redis。'],
  },
  seckill: {
    title: 'Redis 高并发秒杀与电商全链路',
    interviewQuestions: tutorialInterviewQuestions.seckill,
    summary: '这里是一套可交互的商品到支付业务闭环。高并发订单经 RabbitMQ 削峰；Redis Lua 限制集群内同时争抢库存数据库的消费者数量，MySQL 库存事务仍是最终事实；所有跨服务消息都从本地事务 Outbox 发布。',
    steps: ['先启动 MySQL、Nacos、Redis、RabbitMQ，再在 IDEA 运行 gateway、account、product、inventory、cart、order、payment 服务。', '在 HexHub 执行 backend/db/commerce-databases.sql 创建五个服务数据库；各服务启动时只初始化自己的 schema.sql。', '商品服务返回上架商品和价格，购物车仅保存 productId、quantity；客户端传来的价格不会用于结算。', '确认订单时 order-service 通过 OpenFeign 读取购物车和商品报价，再以一个本地事务取得用户唯一活动结算锁，并写入订单、商品/购物车行快照、状态历史和 inventory.reserve Outbox。', 'Outbox Relay 发布持久消息并等待 Publisher Confirm；RabbitMQ 是削峰缓冲，消费失败重试 5 次后进入对应 DLQ。', 'inventory-service 先执行 Redis Lua 分布式并发闸门，跨实例限制同时运行的库存事务；再按 productId 排序锁 MySQL 库存行、校验全部 SKU 并一次性预留。Redis 闸门保护数据库并发，不是库存账本。', '库存结果由库存 Outbox 发布；订单收到成功结果后进入 PENDING_PAYMENT，并通过 cart.clear.v2 只删除结算时未修改的购物车行；库存失败则终止订单且库存不变。', '用户付款时订单服务用 CAS 进入 PAYMENT_PROCESSING，并在同一事务写 payment.requested Outbox；支付消费者在支付库事务中扣买家、入商户、写借贷分录和支付结果 Outbox。', '订单收到支付成功事件后进入 PAID 并 Outbox 通知库存确认销售；超时任务只 CAS 取消仍处于 PENDING_PAYMENT 的订单，再 Outbox 释放库存。'],
    designRationale: [
      { decision: 'Redis Lua 闸门限制全体库存消费者并发', reason: 'Sorted Set + Lua 原子发放带租约的处理令牌，多实例共享并发上限；RabbitMQ 中剩余消息继续排队，保护 MySQL 连接池和热点库存行。', tradeoff: '它限制同时执行数，不是可售库存，也不能取代 SQL 行锁；Redis 不可用时库存消费者 fail-closed，重试耗尽进入 DLQ 并告警。' },
      { decision: 'MySQL 分别维护库存和资金账本', reason: '库存条件更新、预留记录与消费去重在库存库事务中提交；支付库事务同时更新买家与商户余额、双分录和支付 Outbox。', tradeoff: '跨库没有 ACID，流程通过订单状态、Outbox、幂等消费、对账和补偿收敛；异步步骤需要向用户显示处理中。' },
      { decision: '业务变更和待发命令同事务写 Outbox', reason: '订单创建与 inventory.reserve、PAYMENT_PROCESSING 与 payment.requested 分别同事务提交，Relay 重启后仍可发布待发送事件。', tradeoff: 'broker Confirm 后、标记 PUBLISHED 前崩溃会造成重复投递，消费者必须按 eventId/幂等键去重；还要监控积压并处理 DLQ。' },
      { decision: '由订单状态 CAS 决定支付与超时谁先成功', reason: '支付开始和超时取消都条件更新 PENDING_PAYMENT，只有一个会成功；支付成功后才确认库存，取消后通过 Outbox 释放库存。', tradeoff: 'PAYMENT_PROCESSING 不会被超时任务强行取消；毒消息进入 DLQ 后需告警、人工核对并安全重放。' },
    ],
    alternatives: [
      { option: 'MySQL 条件更新 + 同步返回', advantage: '结构简单、一个数据库事务即可保证库存与订单一致，适合普通流量或库存热点不明显的业务。', downside: '高并发请求都落到数据库热行，连接池、锁等待和响应延迟会迅速上升。', whenToUse: '低到中等流量、强同步反馈、优先简单可靠时；先用压测确认数据库余量。' },
      { option: 'Redis Lua 预占 + 同步写 MySQL', advantage: '入口限量和原子预占挡掉大量无效请求，方案比异步订单链路简单。', downside: '合法请求仍在 HTTP 请求线程里等待数据库；数据库写入仍会形成尖峰，进程故障后的预占恢复要有记录。', whenToUse: '流量有热点但数据库还能承受同步成交量，且业务希望立即拿到最终结果时。' },
      { option: 'Redis Lua 并发闸门 + Outbox + MQ + MySQL 预留（本例）', advantage: 'Outbox 消除跨 DB/MQ 双写窗口，消息队列削峰，Redis 限制跨实例库存事务并发，SQL 条件锁保证库存。', downside: '订单状态异步；需要监控 Outbox、队列、租约、死信和数据对账。', whenToUse: '业务接受处理中状态，并且希望隔离秒杀流量与库存数据库写入能力时。' },
      { option: '单靠分布式锁串行扣库存', advantage: '容易理解，少量竞争时可以保护一段临界区。', downside: '锁会把请求串行化；租约过期、进程暂停和重入还要处理，锁本身不能让 Redis、MySQL、MQ 跨系统原子提交。', whenToUse: '小范围互斥操作且确实需要跨实例锁时；库存扣减优先用原子条件更新/Lua，而非把锁当作一致性方案。' },
    ],
    configTitle: 'IDEA 微服务、Redis、RabbitMQ 与独立数据库配置',
    config: `# IDEA 服务默认端口与专属数据库 schema\nproduct-service   8087 → learning_product\ninventory-service 8089 → learning_inventory\ncart-service      8088 → learning_cart\norder-service     8090 → learning_order\npayment-service   8091 → learning_payment\n\n# IDEA 本机依赖\nREDIS_HOST=localhost\nREDIS_PORT=6379\nRABBITMQ_HOST=localhost\nRABBITMQ_PORT=5672\n\n# HexHub 执行一次 backend/db/commerce-databases.sql 创建逻辑库和本地 learning 用户权限。\n# 生产环境为每个服务设置独立数据库账号和最小权限，并从密钥管理系统注入凭据。\n# INVENTORY_REDIS_GATE_MAX_IN_FLIGHT=32 为跨实例并发上限；按连接池、锁等待和压测调整。`,
    codeTitle: '订单 Outbox、Redis 闸门与库存事务',
    code: `// order-service：订单与库存预留命令在一个本地事务中落库\nmapper.insert(order);\nmapper.insertOutbox(eventId, "inventory.reserve.v1", orderNo, json.writeValueAsString(command));\n\n// Relay 在 publisher confirm 成功后标记 PUBLISHED；发送前不直接触碰 RabbitTemplate。\n// inventory-service 的消费者获取 Redis Lua 并发令牌，RabbitMQ 保留排队消息。\ntry (var lease = processingGate.acquire()) {\n  inventoryService.reserve(command); // Redis 保护数据库并发，MySQL 才做最终库存判断\n}\n\n// 多 SKU 先排序锁定和校验，通过后才在同一个库存库事务里逐项预留。\nfor (Line item : sortedItems) {\n  InventoryStock stock = mapper.lockStock(item.productId());\n  if (stock == null || stock.getAvailableStock() < item.quantity()) {\n    throw new InsufficientStockException(item.productId());\n  }\n}\nfor (Line item : sortedItems) {\n  mapper.reserve(item.productId(), item.quantity());\n  mapper.insertReservation(orderNo, item.productId(), item.quantity());\n}\nmapper.insertOutbox(resultEventId, "inventory.reserved.v1", orderNo, payload);`,
    notes: ['Redis 使用 Lua 原子发放有租约的并发令牌，过期租约会被清理；它限制同一时刻运行的库存事务，不是库存来源。Redis 不可用时库存消费者 fail-closed。', '五个电商服务各用 learning_product 等独立 schema；本地共用一个 MySQL 实例，生产部署可再拆成独立数据库集群和账号。', 'Outbox 不代表“消息只投递一次”：Confirm 与标记 PUBLISHED 之间仍可能崩溃，因此消费者必须幂等。DLQ 要告警、核对，修复后再重放。', '真实支付需要渠道适配、回调验签、金额和商户单校验、重复回调保护、退款冲正和渠道对账；本地演示钱包不收真实款项。'],
  },
  mq: {
    title: '消息队列与异步处理',
    interviewQuestions: tutorialInterviewQuestions.mq,
    summary: '消息队列解耦生产者和消费者，适合异步任务、削峰和事件通知；消息可靠性需要生产端确认、持久化和幂等消费共同保证。',
    steps: ['定义稳定的事件契约，消息中包含业务 ID 与事件版本。', '使用确认机制、重试和死信队列处理发送失败与持续失败的消息。', '消费者按业务键实现幂等；跨数据库和 MQ 使用 Outbox 等方案避免双写不一致。'],
    configTitle: 'RabbitMQ 连接配置示例',
    config: `spring:\n  rabbitmq:\n    host: \${RABBITMQ_HOST:localhost}\n    port: \${RABBITMQ_PORT:5672}\n    username: \${RABBITMQ_USERNAME:learning}\n    password: \${RABBITMQ_PASSWORD:learning_pass}\n    publisher-confirm-type: correlated\n    publisher-returns: true`,
    codeTitle: '业务事务写 Outbox，Relay 才负责投递',
    code: `// 订单业务 Service（同一个本地数据库事务）\n@Transactional\npublic void createOrder(Order order, Event event) {\n  orderMapper.insert(order);\n  outboxMapper.insert(event.eventId(), event.type(), event.payload());\n}\n\n// Outbox Relay：只在 RabbitMQ Confirm 且路由成功后标记 PUBLISHED\nCorrelationData cd = new CorrelationData(event.eventId());\nrabbitTemplate.convertAndSend(EXCHANGE, event.type(), typedPayload, cd);\nConfirm confirm = cd.getFuture().get(5, TimeUnit.SECONDS);\nif (!confirm.isAck() || cd.getReturned() != null) retryOutbox(event.id());\nelse outboxMapper.markPublished(event.id());\n\n// 消费者业务幂等：业务写入和 eventId 去重在同一个消费事务\n@Transactional\n@RabbitListener(queues = QUEUE)\npublic void consume(Event event) {\n  if (inboxMapper.insertIgnore(event.eventId()) == 0) return;\n  applyBusinessChange(event);\n}`,
    notes: ['Compose 会启动 RabbitMQ 管理页面 http://localhost:15672（本地开发账号 learning / learning_pass）。', '业务服务只写本地 Outbox；只有 Outbox Relay 调用 RabbitTemplate。发布确认、消费者 ACK、重试和 DLQ 是不同环节。', '本例消费者开启有限指数退避，最终失败进入持久 DLQ；修复后再人工核对和重放，不丢弃异常消息。'],
  },
  transactions: {
    title: '订单支付：资金原子性、幂等与最终一致性',
    interviewQuestions: tutorialInterviewQuestions.transactions,
    summary: '结合秒杀电商完整流程，讲订单与支付服务如何通过状态机和 Outbox 协作。支付服务本地事务原子扣买家、入商户、写复式分录和结果事件，订单服务收到事件后确认订单与库存。',
    designRationale: [
      { decision: '订单和支付服务各自只提交本地事务', reason: '订单服务先原子写 PAYMENT_PROCESSING 状态与 payment.requested Outbox；支付服务再原子写付款单、借方扣款、商户贷方、两条账本分录和 payment result Outbox。', tradeoff: '这不是跨库同步提交，订单状态会短暂处理中；客户端必须按业务单查询状态，不能把“支付命令已受理”当作支付成功。' },
      { decision: '按固定顺序锁定钱包账户，使用条件扣款', reason: '付款始终按账户号排序加锁，并通过 balance >= amount 条件更新做最终防透支保护；扣款和商户入账在同一支付库事务中。', tradeoff: '单个商户账户可能成为热点；交易事务必须短，不可在持有数据库行锁时调用外部支付网络。' },
      { decision: '支付幂等键有数据库唯一约束并绑定请求摘要', reason: '超时后客户端用同一 key 重试会返回同一支付结果；把 key 改用于不同订单则拒绝。订单服务也唯一约束一个用户使用的支付 key，阻止并发把同一 key 绑定到两张订单。', tradeoff: '幂等记录必须保留到重试窗口及对账窗口之后；一个业务动作重试期间调用方必须复用原 key。' },
      { decision: 'Outbox + 至少一次投递 + 消费去重', reason: '订单、支付、库存状态变更各自和待发事件同事务提交。发布成功但更新 outbox 前进程崩溃时可能重复发送，消费方用 eventId、订单状态 CAS 和业务唯一键去重。', tradeoff: '必须运营 outbox 积压、重试、DLQ、人工重放与跨服务对账；不能宣称 exactly-once。' },
    ],
    alternatives: [
      { option: '支付库单事务完成扣款与复式入账（本例）', advantage: '资金侧边界清晰；买家扣款、商户入账、复式流水和支付结果事件原子提交。', downside: '订单库无法参加同一个本地事务；需要 Outbox、状态机、幂等和对账来收敛全流程。', whenToUse: '支付和订单分服务时，先让支付服务守住自己的资金账本不变量。' },
      { option: '复式分录是账本事实，余额是事务内维护的快照', advantage: '不可变借贷分录便于审计、冲正和重算；账户余额快照让普通查询不必每次汇总全部流水。', downside: '分录借贷平衡、币种精度、业务状态和余额快照必须在同一事务维护，并持续做账务对账；账户行依然可能成为热点。', whenToUse: '真实资金账务优先采用复式记账模型；本例用 payment_wallet_account.balance 作为演示主账余额，并在同事务写两条分录，不是银行核心系统。' },
      { option: 'XA / 两阶段提交跨库事务', advantage: '协调多个支持 XA 的资源提交或回滚，业务代码看起来接近全局原子事务。', downside: '协调器和参与者耦合，故障时可能长时间占锁/阻塞，吞吐和可用性受参与者中最慢者影响；外部支付 API 通常不参与 XA。', whenToUse: '参与方少、基础设施明确支持且强一致收益大于阻塞成本的内部系统；需要压测和故障演练。' },
      { option: 'Saga + 补偿交易', advantage: '适合跨服务、长流程和异步步骤，不需要长时间持有全局数据库锁。', downside: '中间状态会对外可见，补偿不是数据库回滚；资金冲正必须新增反向流水、保留审计，不能删除原交易。', whenToUse: '账户、风控、清结算等必须分属服务/数据库时；为每一步定义状态机、超时、补偿和人工异常处理。' },
      { option: '更新主账后直接发送 MQ（无 Outbox）', advantage: '实现代码少、消息延迟低。', downside: '数据库提交后进程崩溃会漏消息；先发消息再提交则可能消费到不存在的交易，是典型双写窗口。', whenToUse: '仅限可丢失的非关键通知；影响余额、对账或审计的事件应使用 Outbox 或等价可靠发布机制。' },
      { option: 'Redis 余额 + 分布式锁', advantage: '读写延迟低，适合可重建的缓存或额度预检查。', downside: 'Redis 故障转移、持久化和锁租约都不能替代借贷分录及数据库审计；缓存与 MySQL 双写仍可能不一致。', whenToUse: '用于缓存、限流或提前拒绝，不作为资金账本；最终扣款回到权威账户存储。' },
    ],
    steps: [
      '用户点击付款后，payment-service 先向 order-service 发起 begin-payment。订单服务使用 CAS 把 PENDING_PAYMENT 改为 PAYMENT_PROCESSING，并在同一事务写 payment.requested Outbox。HTTP 返回处理中，不提前声称支付成功。',
      'Order Outbox Relay 发送持久消息并等待 Publisher Confirm；Relay 崩溃后会重复发布，支付消费者必须支持重复消费。',
      'payment-service 先按 username + Idempotency-Key 查支付记录，再读取订单支付上下文并校验当前支付 key。相同 key 重试不重复扣款，同 key 换订单返回冲突。',
      '支付库 @Transactional 事务插入支付单、按固定顺序锁买家和商户账户、条件扣款、商户入账、插入借方/贷方两条不可变分录，并写支付结果 Outbox。余额不足时不扣款，支付状态 REJECTED。',
      '支付结果 Relay 再发布 payment.succeeded/failed。订单服务以 eventId 去重；成功转 PAID 并发库存 commit，失败且未超时则回到 PENDING_PAYMENT，超时则取消并发库存 release。',
      '超时任务只扫描 PENDING_PAYMENT，并和 begin-payment 使用数据库条件更新竞争。PAYMENT_PROCESSING 不会被误取消；DLQ 中的异常命令必须告警、核对后重放。',
    ],
    configTitle: '五个服务各自使用独立逻辑数据库',
    config: `-- HexHub 一次执行：backend/db/commerce-databases.sql
-- 它创建 learning_product / learning_inventory / learning_cart / learning_order / learning_payment
-- 各服务 application.yml 默认连 localhost:3306 对应 schema，启动时初始化自己的 schema.sql。

-- 启动本地依赖：docker compose up -d mysql nacos redis rabbitmq
-- IDEA 启动 product-service(8087)、cart-service(8088)、inventory-service(8089)、order-service(8090)、payment-service(8091)
-- 生产环境给每个服务配置独立 SQL 用户、数据库权限、连接池和 Secret，禁止跨 schema 查询。

-- 校验成功支付的账本平衡（payment_no 组内分录合计必须为 0）
SELECT payment_no, SUM(amount) AS imbalance
FROM payment_ledger_entry GROUP BY payment_no HAVING SUM(amount) <> 0;`,
    codeTitle: '真实核心代码：PaymentWriteService.charge',
    code: `@Transactional
public PaymentTransaction charge(OrderContext order, String username,
    String idempotencyKey, String requestHash) {
  PaymentTransaction payment = insertProcessingPayment(order, username,
      idempotencyKey, requestHash);
  lockWalletAccountsInStableOrder(username, "merchant:learning");

  boolean debited = mapper.debitIfSufficient("buyer:" + username,
      payment.getAmount()) == 1;
  if (debited) {
    mapper.credit("merchant:learning", payment.getAmount());
    mapper.insertLedger(payment.getPaymentNo(), "buyer:" + username,
        "DEBIT", payment.getAmount().negate());
    mapper.insertLedger(payment.getPaymentNo(), "merchant:learning",
        "CREDIT", payment.getAmount());
    payment.setStatus("SUCCEEDED");
  } else {
    payment.setStatus("REJECTED"); // 没扣款，也不写不平衡的资金分录
  }
  mapper.updateById(payment);
  mapper.insertOutbox(paymentResultEvent(payment));
  return payment; // 数据库提交后，结果 Outbox 可靠投递
}`,
    extraTitle: '订单结果消费：状态机、库存提交与超时补偿',
    extraCode: `@Transactional
public void paymentResult(PaymentResult result) {
  if (mapper.markProcessed(result.eventId()) == 0) return;
  CommerceOrder order = mapper.findByOrderNo(result.orderNo());
  if (!"PAYMENT_PROCESSING".equals(order.getStatus())) return;

  if (result.paid()) {
    transition(order, "PAID");
    writeActionOutbox("inventory.commit.v1", order.getOrderNo());
  } else if (order.getPaymentDeadline().isAfter(now())) {
    transition(order, "PENDING_PAYMENT");
  } else {
    transition(order, "CANCELLED");
    writeActionOutbox("inventory.release.v1", order.getOrderNo());
  }
}`,
    notes: [
      '订单、库存、支付服务分别连接自己的逻辑 schema；服务间只使用 Feign 和 RabbitMQ，不直接查询其他服务的表。',
      '本地支付钱包仅用于演示余额一致性，不是真实支付机构。生产支付要对账单和渠道回调做验签、幂等、金额核验、退款冲正与审计。',
      '余额不足被记录为 REJECTED，不扣买家或商户余额；订单在支付期限内恢复 PENDING_PAYMENT，可用新的幂等键发起新尝试。',
      'Outbox 保证本地状态与待发送事件一起提交，Relay 至少一次发布；生产环境必须监控积压、有限重试、DLQ、人工重放和跨服务对账。',
    ],
  },
  'cache-defense': {
    title: '缓存保护：穿透、击穿、雪崩',
    interviewQuestions: tutorialInterviewQuestions['cache-defense'],
    summary: 'Redis 缓存教学接口读取 demo_form：无效 ID 校验 + 短 TTL 空值防穿透，互斥锁和二次检查防热点 key 击穿，随机 TTL 分散批量过期；Redis 故障时回源数据库。',
    steps: [
      '穿透：请求一个数据库不存在的 ID，每次都打到 MySQL。先校验 id > 0，再把 NOT_FOUND 空值缓存 30 秒；数据变更后按 key 主动删除/更新缓存。布隆过滤器适合高基数且读多写少场景，本例先展示较容易理解的空值缓存。',
      '击穿：单个热点 key 到期瞬间涌入大量请求。一个请求通过 Redis SET NX PX 获取短锁，拿锁后再次读缓存，再回源；其他请求等待缓存重建，超过锁 TTL 仍没有缓存则返回 503，保护 MySQL 不被并发回源打垮。',
      '雪崩：大量 key 在同一时刻过期或 Redis 故障。TTL 加随机抖动打散过期时间；生产还要多级缓存、限流/熔断、热点预热、Redis 高可用与数据库连接池保护。',
      '先在 MySQL CRUD 页创建一条 demo_form，再到这里输入对应 ID。观察 fromCache、found 字段；连续请求同一 ID 对比命中，查询不存在的 ID 看空值缓存效果。实际生产指标应记录命中率、回源量、锁等待、Redis 错误和 DB 慢查询。',
    ],
    configTitle: '缓存 key 与过期策略',
    config: `# 本例缓存 key
learning:cache-demo:form:{id}

# 正常结果：基础 300 秒 + 0~119 秒随机抖动
# 空值：30 秒，防止恶意/错误 ID 持续打穿数据库
# 互斥锁：SET key:lock token NX PX 3000
# 解锁：仅当 value 仍等于自己的 token 时执行 DEL

# 失效模式比较
# Cache Aside：先读 Redis，miss 查 MySQL，再写 Redis（本例）
# 写操作：提交 MySQL 后删除缓存；失败重试/延迟双删需按业务评估
# Redis 持久化是可选恢复能力，不代表缓存一定该恢复或数据是权威来源`,
    codeTitle: '真实实现：缓存 miss 时加锁、二次检查、回源',
    code: `String cacheKey = "learning:cache-demo:form:" + id;
try {
  String cached = redis.opsForValue().get(cacheKey);
  if (cached != null) return decode(cached, id);
  String lockKey = cacheKey + ":lock";
  String token = UUID.randomUUID().toString();
  Boolean acquired = redis.opsForValue().setIfAbsent(
      lockKey, token, Duration.ofSeconds(3));
  if (Boolean.TRUE.equals(acquired)) {
    try {
      cached = redis.opsForValue().get(cacheKey); // Double-check
      if (cached != null) return decode(cached, id);
      return loadAndCache(id, cacheKey);
    } finally {
      redis.execute(UNLOCK, List.of(lockKey), token); // Lua 比较 token 后解锁
    }
  }
  for (int attempt = 0; attempt < 30; attempt++) {
    try { Thread.sleep(100); }
    catch (InterruptedException ex) {
      Thread.currentThread().interrupt(); break;
    }
    cached = redis.opsForValue().get(cacheKey);
    if (cached != null) return decode(cached, id);
  }
  throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
      "热点缓存正在重建，请稍后重试");
} catch (RedisConnectionFailureException ex) {
  return fromDatabase(id); // Redis 断连时 fail-open
}`,
    notes: [
      '互斥锁要用唯一 token 和 Lua 比较后解锁，不能直接 DEL，否则锁过期后可能误删其他请求刚拿到的新锁。',
      '本例是教学级 Cache Aside：写接口没有覆盖 demo_form，因此没有假装实现通用缓存失效。实际增加写操作时应先提交数据库，再删缓存，并处理删缓存失败的重试与观测。',
      '锁失效或 Redis 不可用时的直接回源保留了可用性，但高并发 Redis 故障会冲击 MySQL；生产还需要限流、熔断、隔离舱和降级策略。',
    ],
  },
  elasticsearch: {
    title: 'Elasticsearch：索引设计与搜索优化',
    interviewQuestions: tutorialInterviewQuestions.elasticsearch,
    summary: '可选启动的 Elasticsearch 教学接口，把 MySQL demo_form 批量同步到 ES，展示 text/keyword mapping、多字段召回、排序、浅分页边界和深分页 search_after。重建时先写临时索引，Bulk 成功后原子切换 alias。',
    steps: [
      'ES 是搜索读模型，不应取代 MySQL 事务主库。将 MySQL 中可搜索字段投影到 ES，写入成功后通过 Outbox/MQ 异步同步并做好重放与对账。',
      '在 HexHub 新增表单后，进入本页点击“重建索引”；后端为 name 建立 text + keyword 多字段，description 为 text，createdAt 用 date。',
      '搜索时用 multi_match 跨 name、description 查询，并用 name^3 提升标题权重；精确筛选/聚合/排序用 keyword 字段，全文检索用 text。',
      '本示例限制 page/size 和 from 深度，且关闭精确 total hits 统计以减少开销。线上深分页应使用 search_after + 稳定排序（再加唯一 tie-breaker），多页遍历要求查询和排序不变；需要一致快照时配合 PIT。',
      '中文搜索要评估分词器，标准 analyzer 不保证中文体验。安装/配置 IK 等 analyzer 后建新索引、重建文档再切 alias；mapping 通常不能直接原地改字段类型。',
    ],
    configTitle: '可选 Docker Compose 搜索环境',
    config: `# 在后端环境变量文件 backend/.env 中设为 true
ELASTICSEARCH_ENABLED=true
ELASTICSEARCH_URL=http://localhost:9200

# 只启动可选 ES profile（不会默认占用内存）
docker compose --env-file backend/.env --profile search up -d --build form-service elasticsearch

# Docker 内服务地址：form-service -> http://elasticsearch:9200
# IDEA 本机运行：ELASTICSEARCH_URL=http://localhost:9200
# IDEA Run Configuration 还需要设置 ELASTICSEARCH_ENABLED=true
# 本地演示关闭 security；不可将该配置直接用于公网生产环境

# 重新索引 MySQL 数据
POST /api/search-demo/reindex
# 全文搜索
GET /api/search-demo?keyword=微服务&page=1&size=10`,
    codeTitle: '真实接口：multi_match + 权重 + 确定性排序',
    code: `POST /learning-forms/_search
{
  "from": 0,
  "size": 10,
  "track_total_hits": false,
  "query": {
    "multi_match": {
      "query": "微服务",
      "fields": ["name^3", "description"],
      "type": "best_fields"
    }
  },
  "sort": ["_score", "createdAt", "id"]
}

// Java 使用 RestClient 发出同一 DSL；
// _bulk 按 NDJSON 批量写入，减少逐条 HTTP 往返。`,
    extraTitle: '真实重建策略：新索引完成后切换 alias',
    extraCode: `// 临时版本索引写入所有文档并检查 Bulk errors=false。
// 查询端始终读 learning-forms alias。
POST /_aliases
{
  "actions": [
    {"remove":{"index":"learning-forms-old","alias":"learning-forms"}},
    {"add":{"index":"learning-forms-<uuid>","alias":"learning-forms"}}
  ]
}

// Alias 更新是一个原子请求；重建失败时不要切换，旧索引继续服务。
// 成功后保留旧版本用于回滚，按保留策略清理。`,
    notes: [
      '本机开发环境当前固定 Elasticsearch 8.19.26 单节点，Compose profile 名为 search；ES 关闭安全认证仅限本机学习。Elastic 官方文档也将单节点 Docker 部署定位为开发/测试用途。',
      'text 适合分词全文检索，keyword 适合精确 term/filter、排序和聚合；同一名称可用 multi-fields 同时支持两种需求。',
      '数据同步存在延迟，搜索结果是最终一致读模型。资金余额、库存这类强一致判断必须访问 MySQL 主账或有明确一致性策略，不能依赖 ES 搜索结果。',
    ],
  },
  jvm: {
    title: 'JVM 内存调优与 Full GC 排查',
    summary: '包含可直接用于面试作答的 JVM 核心八股问答，以及 IDEA 实操、GC 日志判读和 Full GC 定位。先讲清原理，再用当前进程指标和 JDK 工具验证；不会通过 System.gc() 或压力分配来伪造问题。',
    steps: [
      '先建立基线：IDEA 运行 form-service，打开交互区查看 heap used/max、非堆占用、GC collector 次数和累计耗时。该 API 是进程快照，collector count/time 是进程启动以来累计值，并不等同于 Full GC 次数。',
      '在 IntelliJ Run Configuration → VM options 打开 G1 和统一 GC 日志。重启服务后，在 Run 控制台搜索 “Pause Full”“To-space exhausted”“Humongous Allocation”“System.gc()” 等关键原因。',
      '读日志的 before→after：例如 `820M->160M(1024M)` 表示本次前后堆使用量与堆容量。Full GC 后存活量长期递增通常要查对象保留/泄漏；Full GC 后降很多但很快再次发生，优先查分配速率、批量大小和堆上限。',
      '定位对象来源：`jcmd <pid> GC.heap_info` 看堆概况；用 JFR 记录分配热点；在确认有泄漏后再看 class histogram/heap dump，并用 MAT 的 Dominator Tree 检查是谁持有对象。heap dump 是高影响诊断，可能暂停应用、触发 GC 并占用大量磁盘，只在可控环境执行。',
      '按证据处理：大批量 byte[]/图片改为流式或分块；无界 Map/本地缓存加容量和过期；ThreadLocal/监听器确保清理；显式 `System.gc()` 先找调用方；堆持续增长再修正留存逻辑。最后才按容器/机器内存重新设 `-Xmx`，为 metaspace、线程栈、direct buffer 和 JVM 本身留出空间。',
    ],
    configTitle: 'IntelliJ Run Configuration：VM options（JDK 17）',
    config: `# 先创建堆转储目录，例如 PowerShell：
New-Item -ItemType Directory -Force D:\\jvm-dumps

# 粘贴到 form-service 的 Run Configuration → VM options
-Xms512m
-Xmx512m
-XX:+UseG1GC
-XX:MaxGCPauseMillis=200
-Xlog:gc*,safepoint=info:stdout:time,uptime,level,tags
-XX:+HeapDumpOnOutOfMemoryError
-XX:HeapDumpPath=D:/jvm-dumps/java_pid%p.hprof

# MaxGCPauseMillis 是目标，不是停顿时间保证；先观察日志再调。`,
    codeTitle: '真实后端接口：读取堆内存和 GC 累计指标',
    code: `MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
MemoryUsage heap = memory.getHeapMemoryUsage();
MemoryUsage nonHeap = memory.getNonHeapMemoryUsage();

List<JvmGcCollectorVo> collectors =
    ManagementFactory.getGarbageCollectorMXBeans().stream()
      .map(gc -> new JvmGcCollectorVo(gc.getName(),
          gc.getCollectionCount(), gc.getCollectionTime()))
      .toList();

return new JvmMetricsVo(System.getProperty("java.version"),
    System.getProperty("java.vm.name"),
    Runtime.getRuntime().availableProcessors(), runtime.getUptime(),
    heap.getUsed(), heap.getCommitted(), heap.getMax(),
    heap.getMax() <= 0 ? null : heap.getUsed() * 100.0 / heap.getMax(),
    nonHeap.getUsed(), collectors);

// GET /api/jvm-demo/metrics
// 接口仅读 MXBean，不调用 System.gc()，也不输出敏感数据。`,
    extraTitle: 'Full GC 现场排查命令（Windows / IDEA）',
    extraCode: `# 找到 IDEA 启动的 Java PID
jcmd -l

# 低影响：看堆概况；持续观察 GC 利用率
jcmd <pid> GC.heap_info
jstat -gcutil <pid> 1000

# JFR 采样约 2 分钟，查看分配热点和停顿
jcmd <pid> JFR.start name=fullgc settings=profile duration=120s filename=D:/jvm-dumps/fullgc.jfr

# 有泄漏证据后才执行：会产生较大文件并可能造成明显停顿
jcmd <pid> GC.class_histogram
jcmd <pid> GC.heap_dump D:/jvm-dumps/heap.hprof

# 排查 native memory 时，需在启动参数先加 -XX:NativeMemoryTracking=summary
jcmd <pid> VM.native_memory summary`,
    notes: [
      'JDK 17 的 server 环境默认使用 G1；先从默认 G1、合理的 Xmx 和 GC 日志开始。不要一上来设置一长串 G1 内部参数，调参必须依据暂停、分配速率和存活集证据。',
      'Full GC 不是单一根因：可能来自显式 GC、老年代回收空间不足/疏散失败、超大对象、堆配置太小或对象长期被引用。先看日志中的 cause 和 GC 前后存活量，不能只凭“CPU 高”就换收集器。',
      'GC MXBean 的 collection count/time 是各收集器累计值，不能直接当 Full GC 统计。区分 Full GC 应读统一日志中的 Pause Full 记录，并关注频率、停顿和回收后存活量。',
      '生产诊断先用 GC 日志/JFR/指标。heap dump 可能请求 Full GC、暂停服务并包含用户数据；要评估影响、保护文件访问权限并确保磁盘空间。',
      '常用命令与 G1 日志解释以 Oracle JDK 17 工具文档为准；不要在服务运行中频繁调用 `jcmd GC.run` 来“清理内存”。',
    ],
    interviewQuestions: [
      {
        question: '1. JVM 运行时数据区有哪些？哪些线程共享，哪些线程私有？',
        answer: '线程私有：程序计数器、Java 虚拟机栈、本地方法栈。程序计数器记录当前线程执行到的字节码位置；虚拟机栈由栈帧组成，每次方法调用创建栈帧，保存局部变量表、操作数栈、动态链接和返回信息；本地方法栈服务于 Native 方法。线程共享：堆和方法区。堆主要存放对象，是垃圾收集器管理的主要区域；方法区保存类元数据、运行时常量池等，HotSpot 从 JDK 8 起以本地内存中的 Metaspace 实现类元数据存储。各区是规范层的逻辑概念，具体实现会随 JVM 和版本变化。'
      },
      {
        question: '2. 堆、栈、方法区分别存什么？会发生什么 OOM？',
        answer: '堆通常存放对象实例和数组；栈帧中放方法执行所需的局部变量、操作数等，局部变量中的引用可以指向堆对象；方法区/Metaspace 存放类元数据、方法信息和运行时常量池等。堆持续无法分配对象可能抛 Java heap space；Metaspace 达到上限且无法扩展可能抛 Metaspace；线程不断创建导致本地线程资源耗尽可能出现 unable to create native thread；栈深度过大可能 StackOverflowError。DirectByteBuffer 等直接内存不属于 Java 堆，耗尽时可能报 Direct buffer memory。定位时先确认异常类型和对应内存区，不能见到 OOM 就盲目加大 -Xmx。'
      },
      {
        question: '3. 一个 Java 对象从 new 到可用，经历什么过程？',
        answer: '先检查类是否已加载、解析和初始化；然后在堆中为对象分配空间。并发环境下分配可通过 TLAB 减少竞争，TLAB 不够时再走共享分配路径。内存分配后对象头等信息初始化为默认值，随后执行构造器中的初始化逻辑。分配可能采用指针碰撞或空闲列表，取决于堆是否规整以及收集器实现。对象地址引用的具体表示还可能受压缩指针等选项影响。'
      },
      {
        question: '4. Java 类加载过程是什么？',
        answer: '通常分为加载、验证、准备、解析、初始化五个阶段，验证、准备、解析合称连接。加载读取字节码并创建 Class 对象；验证检查格式、语义和字节码安全；准备为静态字段分配空间并设置默认值；解析把常量池中的符号引用转为直接引用（实现可以延迟解析）；初始化执行类初始化器 <clinit>，主要是静态变量显式赋值和静态代码块。之后类进入使用阶段，满足卸载条件时才可能被卸载。'
      },
      {
        question: '5. 双亲委派模型是什么？为什么要有它？',
        answer: '类加载器收到加载请求时，先委托父加载器尝试加载；父加载器无法完成时，子加载器才尝试。这能避免应用重复定义 java.lang 等核心类，并让核心 API 的来源更可信。它是常见的类加载器组织方式，不是所有加载都必须严格遵循的不可变规则：线程上下文类加载器、模块系统、OSGi、应用服务器和自定义插件框架都可能使用不同委托策略。排查类冲突时要同时看类名和实际 ClassLoader。'
      },
      {
        question: '6. 垃圾回收如何判断对象可以回收？',
        answer: '主流 JVM 使用可达性分析：从一组 GC Roots 出发沿引用关系遍历，不可达对象才具备被回收的条件。常见 Roots 包括活动线程栈帧中的引用、静态字段引用、JNI 引用、被同步锁持有的对象，以及 JVM 内部引用。不可达不表示立刻回收；对象还可能经过引用处理、并发标记校验或等待下一次回收。finalize 不适合作为资源释放机制，文件、连接等资源应使用 try-with-resources。'
      },
      {
        question: '7. 强、软、弱、虚引用分别有什么区别？',
        answer: '强引用是普通对象引用，只要从 GC Roots 可达就不会被回收。软引用通常表示内存紧张时可回收的缓存候选，但回收时机受 JVM 策略影响，不适合代替有明确容量和过期规则的缓存。弱引用对象在下一次相关 GC 中发现仅有弱可达时即可回收，常用于 WeakHashMap 等场景。虚引用本身不能取到对象，通常配合 ReferenceQueue 感知对象被回收后的清理时机。资源释放仍应优先采用确定性的关闭机制。'
      },
      {
        question: '8. 常见垃圾回收算法是什么？各有什么取舍？',
        answer: '标记清除先标记存活对象再清理垃圾，实现简单但可能产生空间碎片；复制算法把存活对象复制到另一块空间，分配快且无碎片，但需要预留复制空间；标记整理将存活对象移到一端，再清理边界外空间，减少碎片但移动成本较高。分代收集基于对象生命周期差异，在年轻代使用适合高回收率的策略，在老年代使用适合较高存活率的策略。现代收集器会组合这些思路，不能把某个算法简单等同于一个收集器。'
      },
      {
        question: '9. Minor GC、Major GC、Mixed GC、Full GC 有什么区别？',
        answer: 'Young/Minor GC 通常回收年轻代；Major GC 常被用来描述老年代回收，但不同资料和实现中定义不完全一致；G1 的 Mixed GC 会在年轻代之外，选择部分收益较高的老年代 Region 一并回收；Full GC 通常指覆盖整个堆或更大范围、停顿代价较高的回收过程。术语并非所有收集器都严格统一，面试时应说明所讨论的收集器，并以该 JVM 的 GC 日志事件为准。'
      },
      {
        question: '10. Stop-The-World 是什么？并发 GC 是否完全没有停顿？',
        answer: 'Stop-The-World（STW）是 GC 等操作需要暂停应用线程的阶段。并发收集器会让部分标记、整理等工作与应用线程并行，缩短某些停顿，但仍可能有初始标记、最终标记、根扫描或转移暂停等 STW 阶段。并发工作还会消耗 CPU，并可能产生浮动垃圾或需要额外预留空间。选型要综合停顿目标、吞吐量、堆大小、CPU 余量和服务 SLO，不能把“并发”理解成零停顿。'
      },
      {
        question: '11. G1 的核心思路是什么？适合什么场景？',
        answer: 'G1 把堆切分为多个 Region，逻辑上仍有年轻代和老年代；它追踪各 Region 的存活和回收成本，在满足目标停顿时间的前提下优先收集收益较高的区域。G1 有并发标记、年轻代回收和 Mixed 回收阶段，并使用 Remembered Set 跟踪跨 Region 引用。它适用于较大堆、希望控制停顿的通用服务，但停顿目标是预测目标而非保证。Region 中对象占用达到约半个 Region 的大对象按 Humongous 对象处理，可能增加连续 Region 分配压力。'
      },
      {
        question: '12. CMS、Parallel、G1、ZGC 怎么选？',
        answer: 'Parallel GC 偏向吞吐量，适合批处理或停顿容忍度较高的服务；G1 是 JDK 17 服务端常用的均衡选择；ZGC 面向低停顿目标，可在支持的 JDK 与平台上评估，但要测量吞吐、内存和 CPU 成本。CMS 曾以并发低停顿为特点，但已从较新的 JDK 移除，JDK 17 不可用。不能只按堆大小套答案，应以目标延迟、吞吐、硬件、JDK 版本和真实压测数据比较。'
      },
      {
        question: '13. 什么是 Full GC？为什么它通常需要重点关注？',
        answer: 'Full GC 通常是覆盖全堆或更大范围的回收/整理，可能伴随明显 STW，且扫描和整理成本可能随存活对象数量上升。但 Full GC 不是所有收集器都完全相同的统一实现术语，具体事件要读 GC 日志。偶发一次 Full GC 不必然代表故障；应结合频率、停顿分位数、GC 前后存活量、请求延迟和资源利用率判断。'
      },
      {
        question: '14. Full GC 常见原因有哪些？',
        answer: '常见原因包括：老年代空间不足或晋升对象无法容纳；并发标记/疏散失败，例如日志出现 To-space exhausted；大量或连续分配的大对象增加空间压力；堆配置小于实际存活集与峰值需求；显式 System.gc() 或第三方库触发；类元数据空间压力导致回收尝试；长期持有对象导致存活集持续增大。具体原因不能只凭猜测，应看对应 JDK 的 GC 日志 cause、回收前后占用和对象分配/引用证据。'
      },
      {
        question: '15. 如何从 GC 日志判断是否内存泄漏？',
        answer: '先启用统一 GC 日志，观察每次回收前后堆占用、暂停时间、触发原因和回收频率。若 Full/老年代回收后的存活基线在稳定负载下持续上升，且多轮 GC 后仍不回落，应怀疑对象被意外持有；如果回收后占用明显下降但很快因高分配速率再次上升，更像分配压力或峰值批量过大。还要排除流量增长、缓存预热、部署变化和堆配置变化。用 JFR 找分配来源，用 heap dump 对比对象数量和 Dominator Tree 找引用链，最后修复持有者并在同等负载下复测。'
      },
      {
        question: '16. 生产出现 Full GC，推荐的排查顺序是什么？',
        answer: '第一，确认影响：暂停时间、发生频率、错误率和延迟。第二，收集时间线：GC 统一日志、JVM/容器内存、请求量和发布记录。第三，读 GC 原因及前后堆占用，判断是分配压力还是回收后存活量高。第四，用 JFR、分配采样、线程/类指标逐步缩小范围；必要时在评估暂停、磁盘和隐私风险后采集 class histogram 或 heap dump。第五，定位对象分配路径或引用链并修复。第六，在相同压测下验证，比较 GC 暂停、存活集、吞吐和业务延迟。避免一上来重启、频繁手动 GC 或直接改一堆参数导致证据丢失。'
      },
      {
        question: '17. 内存泄漏和内存溢出有什么区别？',
        answer: '内存泄漏是对象已无业务用途，却仍被引用链持有，导致不能回收；内存溢出是某个内存区域无法满足分配而抛出错误。泄漏可能最终引发堆 OOM，但高峰流量、超大批次、堆过小、线程过多或直接内存耗尽也会 OOM，并非都属于泄漏。诊断要看 OOM 类型、堆曲线、GC 后存活基线和对象引用路径。'
      },
      {
        question: '18. JVM 调优通常先调哪些参数？',
        answer: '先确认 JDK、容器内存限制、服务延迟/吞吐目标和基线，再选择收集器。常用参数包括 -Xms/-Xmx 控制初始/最大堆，-Xlog:gc* 启用 GC 统一日志，-XX:+HeapDumpOnOutOfMemoryError 与 -XX:HeapDumpPath 配置 OOM 时的转储。G1 的 -XX:MaxGCPauseMillis 是期望目标，不是硬保证。堆大小应给 Metaspace、线程栈、直接内存、JIT 和本地库留出容器余量。每次只改少量参数，用同一负载比较延迟、吞吐、GC 和进程 RSS。'
      },
      {
        question: '19. -Xms 和 -Xmx 设置成一样有什么优缺点？',
        answer: '相同设置可减少堆动态扩缩造成的不确定性，常见于有明确容量预算的服务；代价是进程启动后可能更早提交较大的堆，降低同机密度，并不意味着整个堆立即全部驻留物理内存。容器环境需要同时看 JVM 对容器限制的识别、RSS 和其他本地内存开销，不能把 -Xmx 直接设成容器总内存。开发环境可以先用较小且明确的值，生产值需由压测和容量预算确定。'
      },
      {
        question: '20. 为什么不建议用 System.gc() 解决 Full GC 或内存占用？',
        answer: 'System.gc() 只是向 JVM 请求执行 GC，不能保证立即回收，更不能释放仍被引用的对象。它可能触发代价较高的回收停顿，反而恶化延迟；频繁调用还会干扰收集器策略。应找出对象为什么仍可达、是否有无界缓存或批量处理，再修复生命周期和容量控制。除非有经过评估的特殊场景，否则不要把显式 GC 当作业务代码的内存管理方案。'
      },
      {
        question: '21. 怎么回答“Full GC 后内存还是很高”这个问题？',
        answer: '先确认日志中的回收范围和 GC 是否成功完成，再比较回收前后的堆占用。如果 Full GC 后仍高，说明大量对象仍可达或堆容量配置/对象规模需要进一步评估；它本身不能直接证明泄漏。用 heap dump 或类直方图识别占用对象，再通过 MAT 的 Dominator Tree 和 GC Roots 路径找持有者；重点检查静态集合、缓存、监听器、ThreadLocal、会话、队列和未关闭任务。若是合理的大存活集，评估数据模型、缓存上限、批次和容量；修复后复测回收后基线。'
      },
      {
        question: '22. 什么是 TLAB？它和对象分配有什么关系？',
        answer: 'TLAB（Thread-Local Allocation Buffer）是堆中为每个线程预留的一小块分配缓冲区。线程能在自己的 TLAB 内快速分配小对象，减少多个线程竞争共享堆分配指针的同步开销。TLAB 空间不足时，JVM 可申请新的 TLAB 或转到共享分配路径。它优化的是分配路径，不是独立的内存区域或垃圾收集器；不要在缺少分配分析时随意调整 TLAB 参数。'
      },
      {
        question: '23. 什么是逃逸分析和标量替换？',
        answer: '逃逸分析尝试判断对象是否会逃出方法或线程的可见范围。JIT 若证明对象不逃逸，可能进行锁消除、标量替换等优化；标量替换可能把对象字段拆成局部值，从而避免实际对象分配。它是运行时编译器的优化，不应依赖它来保证对象一定不进入堆，也不应把“栈上分配”当成所有局部对象的固定事实。是否生效要结合 JIT 编译、代码形态和运行数据分析。'
      },
      {
        question: '24. OOM 时如何保留现场？',
        answer: '可配置 -XX:+HeapDumpOnOutOfMemoryError 和 -XX:HeapDumpPath=/可控磁盘路径/heap.hprof，并确保磁盘容量、权限、保留策略和敏感数据保护。GC 日志应持续采集到集中日志或文件；JFR 可按需保留环形记录或在异常时转储。堆转储可能非常大、造成明显停顿，并包含业务数据，不应未经评估直接在高峰生产执行。若怀疑 native memory，还要结合进程 RSS、线程数、NMT（需启动时开启）和容器指标。'
      },
    ],
  },
  logging: {
    title: '日志、审计与链路追踪',
    interviewQuestions: tutorialInterviewQuestions.logging,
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
    interviewQuestions: tutorialInterviewQuestions.deploy,
    summary: '从 Vue 静态资源构建 Nginx 镜像，讲清镜像、容器和宿主机挂载的区别，再按“本机 Docker → 服务器/镜像仓库 → Kubernetes”逐步部署。默认配置适配你的运行方式：Docker 启前端，Spring 微服务仍由 IDEA 启动。',
    steps: [
      '确认前端生产 API 地址使用相对路径 /api。浏览器请求先到 Nginx，再由 Nginx 转给 Spring Cloud Gateway；这样本机、服务器和 K8s 都不必把后端地址写死进前端构建产物。',
      '在仓库根目录执行 docker compose --env-file backend/.env --profile frontend up -d --build frontend。前端容器监听宿主机 3000 端口；默认 API_UPSTREAM=host.docker.internal:8081，适合你在 IDEA 启动 Gateway。',
      '区分 image、container 和 mount：image 是只读模板，container 是运行实例；宿主机挂载的是目录/文件，不是把 Docker 镜像“挂载”到宿主机。开发时可把 dist 或 Nginx 配置 bind mount 进容器；生产应优先把静态文件和 Nginx 配置打进不可变镜像。',
      '查看页面后用 docker compose --profile frontend logs -f frontend 排查 Nginx；浏览器打开 http://localhost:3000，登录和 API 请求应经 Nginx 转发到本机 IDEA Gateway:8081。',
      '部署服务器时在本机或 CI 构建带版本号的镜像，推到 Docker Hub/GHCR/企业 Registry；服务器 docker login 后 pull 并运行。不要把源码 bind mount 到生产容器，也不要把 API Key 或密码写进镜像。',
      'Kubernetes 中 Deployment 管副本和滚动升级，Service 给 Pod 提供稳定集群内地址，Ingress/Gateway API 暴露 HTTP 入口。frontend Nginx 通过 gateway-service:8081 访问同一命名空间内的 Gateway Service。',
      '修改 K8s Deployment 镜像 tag 后观察 rollout status；异常时 rollout undo 回滚。部署前确保集群能拉镜像、Ingress Controller 已安装，域名 DNS 已指到入口负载均衡器。',
    ],
    configTitle: '实际 Nginx 配置：静态 SPA、API 反代与 SSE',
    config: `server {\n  listen 8080; # 非 root Nginx 镜像使用高端口\n  root /usr/share/nginx/html;\n  index index.html;\n\n  location = /healthz { return 200 "ok\\n"; }\n\n  # AI 流式响应必须关闭代理缓冲\n  location /api/ai/chat/ {\n    proxy_pass http://\${API_UPSTREAM};\n    proxy_http_version 1.1;\n    proxy_set_header Connection "";\n    proxy_buffering off;\n    proxy_read_timeout 3600s;\n  }\n\n  location /api/ {\n    proxy_pass http://\${API_UPSTREAM}; # 保留 /api 前缀\n    proxy_set_header Host $host;\n    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;\n    proxy_set_header X-Forwarded-Proto $scheme;\n  }\n\n  location /uploads/ {\n    proxy_pass http://\${API_UPSTREAM};\n  }\n\n  location / { try_files $uri $uri/ /index.html; }\n}`,
    codeTitle: '真实前端镜像：frontend/Dockerfile 多阶段构建',
    code: `FROM node:22-alpine AS build\nWORKDIR /workspace\nRUN npm install --global pnpm@11.16.0\n# 真实源码教程引用仓库 backend/，构建上下文必须是仓库根目录\nCOPY frontend/ frontend/\nCOPY backend/ backend/\nWORKDIR /workspace/frontend\nRUN CI=true pnpm install --frozen-lockfile\nRUN pnpm -F @vben/web-antd build\n\n# 运行镜像只保留静态文件和 Nginx，不带 Node/pnpm/源码\nFROM nginxinc/nginx-unprivileged:stable-alpine AS runtime\nENV API_UPSTREAM=host.docker.internal:8081\nCOPY --from=build /workspace/frontend/apps/web-antd/dist /usr/share/nginx/html\nCOPY frontend/deploy/default.conf.template /etc/nginx/templates/default.conf.template\nEXPOSE 8080`,
    extraTitle: '本机、宿主机挂载、镜像仓库与服务器运行命令',
    extraCode: `# 1) 仓库根目录构建镜像；Dockerfile build context 是仓库根目录（教程会读取 backend/ 真实源码）\ndocker build -f frontend/Dockerfile -t learning-frontend:1.0.0 .\n\n# 2) 单独运行前端容器；IDEA 的 Gateway 在宿主机 8081\ndocker run -d --name learning-frontend -p 3000:8080 \\\n  -e API_UPSTREAM=host.docker.internal:8081 \\\n  --add-host=host.docker.internal:host-gateway \\\n  learning-frontend:1.0.0\n\n# 3) 开发时把宿主机 dist 目录只读挂载到容器（PowerShell）\ndocker run --rm -p 3000:8080 \\\n  -e API_UPSTREAM=host.docker.internal:8081 \\\n  --mount "type=bind,source=$((Resolve-Path 'frontend/apps/web-antd/dist').Path),target=/usr/share/nginx/html,readonly" \\\n  learning-frontend:1.0.0\n# 镜像本身不挂载到宿主机；挂载的是宿主机文件夹/配置。\n\n# 4) 推送镜像到仓库（替换 registry 与账号）\ndocker tag learning-frontend:1.0.0 registry.example.com/team/learning-frontend:1.0.0\ndocker login registry.example.com\ndocker push registry.example.com/team/learning-frontend:1.0.0\n\n# 5) Linux 服务器从 Registry 拉取并启动\ndocker pull registry.example.com/team/learning-frontend:1.0.0\ndocker run -d --name learning-frontend --restart unless-stopped \\\n  -p 80:8080 -e API_UPSTREAM=host.docker.internal:8081 \\\n  --add-host=host.docker.internal:host-gateway \\\n  registry.example.com/team/learning-frontend:1.0.0\n# 若 Gateway 也在同一个 Docker network，改为 API_UPSTREAM=gateway-service:8081。`,
    frontendTitle: 'Kubernetes：Deployment + Service + Ingress',
    frontendCode: `# 先把镜像推到集群节点可访问的 Registry，改 deploy/k8s/frontend.yaml 中 image。\ndocker buildx build --platform linux/amd64 \\\n  -f frontend/Dockerfile \\\n  -t registry.example.com/team/learning-frontend:1.0.0 \\\n  --push .\n\n# 应用清单、检查滚动发布状态\nkubectl apply -f deploy/k8s/frontend.yaml\nkubectl rollout status deployment/learning-frontend\nkubectl get pods,svc,ingress\n\n# 更新与回滚\nkubectl set image deployment/learning-frontend \\\n  frontend=registry.example.com/team/learning-frontend:1.0.1\nkubectl rollout status deployment/learning-frontend\nkubectl rollout undo deployment/learning-frontend\n\n# 私有仓库：先在相同 namespace 创建 regcred，\n# 再在 Pod template 配置 imagePullSecrets。`,
    notes: [
      'Compose 加了可选 frontend profile，不会随默认 Compose 启动；它默认连宿主机 IDEA Gateway。若 Gateway 也在 Compose 网络，设置 FRONTEND_API_UPSTREAM=gateway-service:8081。',
      '镜像是可分发的应用模板，容器才是它的运行实例；bind mount 映射宿主机目录到容器路径，named volume 由 Docker 管理。Docker 官方建议生产应用代码留在镜像内，bind mount 更适合开发时共享代码或配置。',
      '浏览器中的 /api 是相对站点的请求路径。Nginx 的 API_UPSTREAM 是运行时环境变量，因此更换服务器地址通常只需改容器配置，不需要重新打前端包。',
      'Docker Compose 单机部署可行；多节点自愈、滚动升级和服务发现可使用 Kubernetes。Deployment 的 image 必须是所有节点能拉取的镜像地址，私有仓库需要同 Namespace 的 imagePullSecret。',
      'Ingress 需要集群安装 Ingress Controller 才会实际转发；Kubernetes Ingress API 已冻结，新的平台也可以评估 Gateway API。TLS 证书和公网 DNS 需由服务器/集群入口配置。',
      '此 K8s 清单只部署前端。若后端微服务仍在 IDEA 或服务器宿主机，集群 Pod 无法直接使用 host.docker.internal；要让 API_UPSTREAM 指向集群可路由的 Gateway Service 或可访问的 HTTPS 域名。',
    ],
  },
  'ai-rag': {
    title: 'AI 对话与 RAG：上下文、异步知识导入和联网兜底',
    interviewQuestions: tutorialInterviewQuestions['ai-rag'],
    summary: 'Vue 页面经 Gateway/Nacos 调用 ai-service 与 knowledge-service；RabbitMQ 异步导入 Dify 知识库，聊天使用受限历史窗口、Dify 检索和可选 Tavily 兜底。',
    steps: ['读 docs/ai-rag-stage-2.md 的时序图，先区分 Chat API Key、Knowledge API Key 和 Tavily Key。', '复制 .env.example 为本机 .env 并填自己的 Dify；设置 DIFY_DATASET_IDS 后聊天才会执行 Dify 数据集召回。', '已有数据库执行 backend/ai-service 与 backend/knowledge-service 的 schema.sql；理解 ai_conversation、knowledge_ingestion_job、knowledge_source 的用途。', 'IDEA 启动 KnowledgeServiceApplication 8085，再重启 Gateway 8081 读取 /api/knowledge/**；登录前端进入“功能示例 → Dify 知识库”。', '上传图片/Excel/PDF、提交公网网页，查看 QUEUED→PROCESSING→INDEXING→SUCCEEDED 状态；图片由已发布的 Dify 视觉 Chatflow 生成描述并进入索引。', '微博仅导入有授权的正文/API；配置 WEIBO_API_URL、WEIBO_ACCESS_TOKEN、WEIBO_DATASET_ID 后验证近月同步、postId 去重与 90 天过期清理。', '打开 AI 对话编辑问题并切分支；每轮只注入最近 AI_CONTEXT_MAX_MESSAGES 条和 AI_CONTEXT_MAX_CHARS 字符，知识库低分时才查 Tavily。'],
    configTitle: '服务端环境变量（IDEA Run Configuration / Compose .env）',
    config: `DIFY_BASE_URL=http://localhost/v1\nDIFY_CHAT_API_KEY=app-...\nDIFY_KNOWLEDGE_API_KEY=dataset-...\nDIFY_DATASET_IDS=dataset-uuid\nAI_CONTEXT_MAX_MESSAGES=12\nAI_CONTEXT_MAX_CHARS=16000\nTAVILY_API_KEY=\nWEIBO_API_URL=\nWEIBO_ACCESS_TOKEN=\nWEIBO_DATASET_ID=`,
    codeTitle: '真实接口代码：文件进入异步索引队列',
    code: `@PostMapping(value = "/documents/upload",\n    consumes = MediaType.MULTIPART_FORM_DATA_VALUE)\npublic Map<String, Object> upload(Principal principal,\n    @RequestParam String datasetId,\n    @RequestPart("file") MultipartFile file) {\n  return ingestion.submitFile(\n      principal.getName(), datasetId, file);\n}\n\n// Controller 只做 HTTP 编排；Service 校验并写任务表，再投递 RabbitMQ。`,
    notes: ['完整对话保存在 MySQL；仅最近窗口进入模型，减少无限上下文的延迟与成本。', '知识库图片通过 Dify 视觉 Chatflow 生成可检索的描述与文字；PDF 和 Excel 由 Dify 所选解析器处理。本项目负责受限上传、异步任务和状态追踪。', 'Tavily 是可选外部搜索 API；必须配置自己的 Key。微博不会爬取登录页面，月同步只调用显式配置的授权 JSON API。', 'Dify/Tavily/微博凭据没有配置时仅验证本地服务、鉴权与防 SSRF，不能将其说成真实检索已跑通。'],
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
    files: ['backend/account-service/src/main/java/com/learning/cloud/controller/AuthController.java', 'backend/account-service/src/main/java/com/learning/cloud/service/impl/AccountAuthServiceImpl.java', 'backend/account-service/src/main/java/com/learning/cloud/config/AccountPasswordInitializer.java', 'backend/common/src/main/java/com/learning/cloud/JwtService.java', 'backend/account-service/src/main/java/com/learning/cloud/security/JwtAuthFilter.java', 'backend/account-service/src/main/java/com/learning/cloud/service/TokenRevocationService.java', 'backend/account-service/src/main/java/com/learning/cloud/mapper/RevokedTokenMapper.java', 'backend/account-service/src/main/resources/schema.sql'],
    verify: ['POST /api/auth/login，body 用 {"username":"admin","password":"123456"}。', '把 data.accessToken 放进 Authorization: Bearer 请求 /api/users/me。', '携带当前 Bearer 调用 POST /api/auth/logout，预期 204；再用同一 Token 访问 /api/users/me，预期 401。', '用错误密码登录，预期 401。'],
    pitfalls: ['JWT 是签名令牌，不是加密的密码保险箱；不要把密码放进 Token。', '服务端只保存 Token 的 SHA-256 摘要到期时间，不保存原始令牌；登出 API 必须携带 Bearer Token。', '本项目 OAuth 流程是模拟授权，不是正式 OAuth2 身份服务。'],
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
    verify: ['通过 8081 调用登录、表单和电商商品接口；再对照业务服务端口直连。', '确认 /api/store/products 路由到 product-service，/api/store/orders 路由到 order-service。', '观察 gateway 日志中的路由与服务发现错误。'],
    pitfalls: ['请求路径未匹配 Path 谓词会得到 404。', 'Gateway 使用 lb:// 服务名需要服务已注册到 Nacos。'],
    exercises: ['新增一个 /api/demo/** 路由并指向新服务名。', '解释浏览器只需要访问 Gateway 端口的原因。'],
  },
  openfeign: {
    files: ['backend/common/src/main/java/com/learning/cloud/client/AccountRbacClient.java', 'backend/form-service/src/main/java/com/learning/cloud/security/FormJwtAuthFilter.java', 'backend/account-service/src/main/java/com/learning/cloud/controller/InternalRbacController.java', 'backend/form-service/src/main/java/com/learning/cloud/FormServiceApplication.java'],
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
    files: ['backend/inventory-service/src/main/resources/application.yml', 'compose.yaml', 'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryProcessingGate.java', 'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryService.java'],
    verify: ['docker exec spring-learning-redis redis-cli PING 应返回 PONG。', '观察 inventory-service 的 commerce:inventory:in-flight Sorted Set 租约；它限制在途 MySQL 事务，不表示可售库存。', '停止 Redis 后确认闸门 fail-closed：消费者不扣库存且消息按队列策略重试；MySQL 的库存和预留表仍是恢复依据。'],
    pitfalls: ['Redis key 要有清晰前缀、生命周期和恢复策略。', 'AOF 有助于恢复 Redis 数据，但不能代替 MySQL 业务订单。'],
    exercises: ['用 Redis CLI 设置带 TTL 的临时 key，再观察过期。', '解释主从复制和 Sentinel 故障转移分别解决什么问题。', '阅读 InventoryProcessingGate 的 Lua 脚本，解释 Redis 租约与 MySQL 条件扣减的职责边界。'],
  },
  seckill: {
    files: ['backend/product-service/src/main/java/com/learning/cloud/controller/ProductController.java', 'backend/product-service/src/main/java/com/learning/cloud/service/ProductCatalogService.java', 'backend/cart-service/src/main/java/com/learning/cloud/controller/CartController.java', 'backend/cart-service/src/main/java/com/learning/cloud/mapper/CartItemMapper.java', 'backend/cart-service/src/main/java/com/learning/cloud/service/CartService.java', 'backend/cart-service/src/main/java/com/learning/cloud/service/CartEventConsumer.java', 'backend/cart-service/src/main/resources/schema.sql', 'backend/order-service/src/main/java/com/learning/cloud/controller/OrderController.java', 'backend/order-service/src/main/java/com/learning/cloud/mapper/CommerceOrderMapper.java', 'backend/order-service/src/main/java/com/learning/cloud/entity/CommerceOrderItem.java', 'backend/order-service/src/main/java/com/learning/cloud/service/OrderCheckoutService.java', 'backend/order-service/src/main/java/com/learning/cloud/service/OrderWriteService.java', 'backend/order-service/src/main/java/com/learning/cloud/service/OrderOutboxRelay.java', 'backend/order-service/src/main/java/com/learning/cloud/service/OrderWorkflowService.java', 'backend/order-service/src/main/java/com/learning/cloud/service/OrderExpirationScheduler.java', 'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryProcessingGate.java', 'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryService.java', 'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryCommandConsumer.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentService.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentWriteService.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentCommandConsumer.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentOutboxRelay.java', 'backend/db/commerce-databases.sql'],
    verify: ['登录后进入“秒杀实战”，加入上架商品并确认订单；购物车的价格只用于显示，后端以商品服务报价为准。', '查 RabbitMQ 管理页：订单服务 Outbox Relay 发布 inventory.reserve.v1，Publisher Confirm 后 Outbox 才会标记 PUBLISHED。', '在 Redis 检查 commerce:inventory:in-flight 有界租约集合；并发消费者数量不超过 app.inventory.redis-gate.max-in-flight。', '观察库存预留结果：全部商品可用才会整单预留；库存不足则订单 REJECTED，任何商品库存都不扣。', '支付后订单先显示 PAYMENT_PROCESSING；支付服务事务完成扣买家、入商户、写两条分录，再由 Outbox 推进订单 PAID 和库存 COMMITTED。', '将订单设为已过期的 PENDING_PAYMENT 后，调度器只能成功取消一次并通过 Outbox 释放预留库存。'],
    pitfalls: ['Redis 闸门控制库存数据库的并发，不是库存权威值；可售数量以 inventory-service 的 MySQL 条件更新为准。', 'PAYMENT_PROCESSING 不参与超时取消竞争，避免支付请求已被可靠受理后又错误释放库存。', 'RabbitMQ 采用至少一次投递；消费者幂等，DLQ 必须告警、核对和人工安全重放。', '本地每个服务使用独立 schema，但同一 MySQL 实例；生产环境再隔离实例、账号、网络与备份。'],
    exercises: ['将并发闸门上限调成 2，再并发确认多笔订单，观察 RabbitMQ 缓冲和 Redis 全局令牌上限。', '模拟支付服务停止：Outbox 命令保持可重发，订单维持 PAYMENT_PROCESSING；恢复后检查支付事件和订单状态最终收敛。', '构造消费者 DLQ 消息，修复后按 eventId 重放，并验证订单、库存与账本没有重复变化。'],
  },
  mq: {
    files: ['backend/order-service/src/main/java/com/learning/cloud/service/OrderWriteService.java', 'backend/order-service/src/main/java/com/learning/cloud/service/OrderOutboxRelay.java', 'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryOutboxRelay.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentOutboxRelay.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentCommandConsumer.java', 'backend/order-service/src/main/resources/application.yml', 'compose.yaml'],
    verify: ['打开 http://localhost:15672 登录 learning / learning_pass 查看 commerce.* 队列与对应 .dlq。', '创建订单后查 commerce_order 与 commerce_order_outbox，确认订单状态和待发事件一起提交。', 'Relay 等到 confirm+路由成功后标记 PUBLISHED；消费者成功处理后 ACK。', '注入临时消费错误，检查指数重试；重试耗尽后消息应进入相应 DLQ 并触发人工处理。'],
    pitfalls: ['仅调用 convertAndSend 不等于消息已被消费。', '生产端确认、消费者 ACK、重试、死信和幂等是不同环节。'],
    exercises: ['定义带 eventId 的订单事件并说明重复消费如何避免重复业务。', '画出 Outbox 表、消息发布器和消费者之间的重试流程。'],
  },
  transactions: {
    files: ['backend/order-service/src/main/java/com/learning/cloud/service/OrderWorkflowService.java', 'backend/order-service/src/main/java/com/learning/cloud/service/OrderOutboxRelay.java', 'backend/payment-service/src/main/java/com/learning/cloud/controller/PaymentController.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentService.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentWriteService.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentCommandConsumer.java', 'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentOutboxRelay.java', 'backend/payment-service/src/main/java/com/learning/cloud/mapper/PaymentMapper.java', 'backend/payment-service/src/main/resources/schema.sql'],
    verify: ['先在电商全链路页面创建订单并等待 PENDING_PAYMENT，然后发起支付。', '支付接口只受理请求并返回 PROCESSING；订单服务写入 PAYMENT_PROCESSING 和 payment.requested Outbox 后，支付消费者才会实际扣款。', '成功后查看买家余额与支付账本：买家负数借方、merchant:learning 正数贷方合计为 0。', '用相同幂等键重复请求不得重复扣款；把相同 key 用于另一订单应返回冲突。', '支付成功后库存 RESERVED 转 COMMITTED；过期未支付订单转 CANCELLED，并通过 Outbox 释放库存。', '停止 payment-service 时，订单请求事件仍留在 order Outbox；恢复后 Relay 发布。查看 RabbitMQ Confirm、消息 ACK、DLQ 和 payment_outbox。'],
    pitfalls: ['跨服务调用无法靠一个 @Transactional 自动覆盖两个数据库和 RabbitMQ。', '资金使用 DECIMAL，不用 float/double；更新余额要条件 SQL、行锁和不可变流水。', '不要把“消息已发出”当作 MQ 已接收；检查 Publisher Confirm、Outbox 状态和消费者日志。'],
    exercises: ['给支付消费者加入渠道交易号和回调验签，设计回调重复、乱序、超时的幂等测试。', '写一条只读对账 SQL，检查每张 payment_no 的借贷分录合计是否为 0，再比较买家/商户余额快照与流水汇总。', '设计支付 Outbox 积压与 payment.requested DLQ 的告警阈值、核对步骤和可审计重放流程。'],
  },
  'cache-defense': {
    files: ['backend/form-service/src/main/java/com/learning/cloud/controller/CacheDemoController.java', 'backend/form-service/src/main/java/com/learning/cloud/service/CacheDefenseService.java', 'backend/form-service/src/main/java/com/learning/cloud/mapper/DemoFormMapper.java', 'backend/form-service/src/main/resources/application.yml', 'compose.yaml'],
    verify: ['使用有效 demo_form.id 连续请求本页交互区；第一次 fromCache=false，之后应命中缓存。', '使用不存在但为正数的 id，观察 found=false；重复查询仍走短 TTL 空值。', '用 id=0 验证请求在服务端被拒绝，不访问 MySQL。', '并发请求同一个刚过期 key，确认一个请求持锁回源，其他请求等待；锁 TTL 内仍未重建则得到 503，MySQL 不会被所有请求同时打穿。', '停止 Redis 后观察 fail-open 回源，同时注意高并发情况下生产需要限流/熔断。'],
    pitfalls: ['缓存空值要短 TTL，避免新插入数据被长期隐藏；新增/更新后要主动失效。', '雪崩与击穿不是一种问题：随机 TTL 缓解集中失效；互斥/逻辑过期解决单热点失效。', 'Redis 故障 fail-open 不等于无风险，会把负载转给 MySQL。'],
    exercises: ['增加逻辑过期 stale-while-revalidate，再与互斥锁方案比较延迟与一致性。', '给缓存添加命中率、回源量和锁等待指标，并设置数据库保护限流。'],
  },
  elasticsearch: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/controller/ElasticsearchDemoController.java', 'backend/form-service/src/main/java/com/learning/cloud/service/ElasticsearchDemoService.java', 'backend/form-service/src/main/resources/application.yml', 'backend/gateway-service/src/main/resources/application.yml', 'compose.yaml'],
    verify: ['在 backend/.env 设置 ELASTICSEARCH_ENABLED=true，再执行 docker compose --env-file backend/.env --profile search up -d --build form-service elasticsearch。', '用 curl http://localhost:9200/_cluster/health 或浏览器确认本地 ES 可访问。', '登录学习页点击“从 MySQL 重建索引”，在表单页新建一条记录，再次重建。', '搜索标题关键词，查看命中片段与 score；试 page=1001 验证深分页被后端拒绝。', '验证 ES 未启动时其余微服务仍能正常启动；搜索请求显示明确的依赖错误。'],
    pitfalls: ['ES 可重建，MySQL 是源数据；mapping 变更用新索引重新灌数并通过 alias 原子切换。', '本机关闭 ES 安全验证只为演示；生产必须启用认证、TLS、网络隔离和快照。', '标准分词器对中文不一定合适；中文分词、同义词和拼写纠错都要用真实搜索词评估。'],
    exercises: ['添加 status keyword filter 和日期 range filter，设计避免 fielddata 的 mapping。', '实现 PIT + search_after 深分页，并保证排序字段包含唯一 tie-breaker。', '设计 Outbox 到 ES 的消费者和全量/增量对账流程。'],
  },
  jvm: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/controller/JvmMetricsController.java', 'backend/form-service/src/main/java/com/learning/cloud/service/JvmMetricsService.java', 'backend/form-service/src/main/java/com/learning/cloud/vo/JvmMetricsVo.java', 'backend/form-service/src/main/java/com/learning/cloud/vo/JvmGcCollectorVo.java', 'backend/gateway-service/src/main/resources/application.yml'],
    verify: ['IDEA 的 form-service VM options 加入 GC 日志选项并重启；确认 Run 控制台开始输出 GC/ safepoint 日志。', '登录后打开 JVM 教程页，点击刷新指标；核对 Java 版本、最大堆、当前堆和各 collector 累计 count/time。', '执行 jcmd -l 找到 form-service PID，再运行 jcmd <pid> GC.heap_info 与 jstat -gcutil <pid> 1000。', '开始 JFR 后用 JDK Mission Control 查看分配热点；对照 GC 日志中的 Pause Full 原因和回收后存活量分析。', '确认请求 GET /api/jvm-demo/metrics 只返回监控指标，不会主动执行 GC。'],
    pitfalls: ['MxBean collector 时间和次数不是 Full GC 统计；Full GC 要从 `-Xlog:gc*` 日志识别。', 'heap dump/class histogram 有显著性能影响，先 JFR 和日志缩小范围，再在低峰/测试环境执行。', '容器 Xmx 不能等于容器总内存；线程栈、metaspace、direct memory、JIT 和 native 库都要留空间。'],
    exercises: ['记录一段稳定流量的 GC 基线，再对比一次批量导入，分析分配速率和回收后存活量变化。', '用 JFR 找到一次高分配路径，将其改成分页/流式处理，然后比较暂停时间和堆峰值。', '为 Full GC 告警设计基于次数、停顿总时长和回收后老年代占用的组合阈值，避免单次 Full GC 就误报。'],
  },
  concurrency: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/config/ConcurrencyExecutorConfig.java', 'backend/form-service/pom.xml', 'frontend/apps/web-antd/src/views/learning/lessons.ts'],
    verify: ['启动 IDEA 中的 form-service，确认 businessExecutor Bean 成功初始化。', '在 IDEA Evaluate Expression 中查看 businessExecutor.getThreadPoolExecutor() 的 poolSize、activeCount、queue size 和 completedTaskCount。', '按教程中的 CompletableFuture 示例，将两个相互独立的只读调用提交给同一个专用 Executor，并记录总耗时。', '将 queueCapacity 暂时调小，在隔离的本地练习中观察 AbortPolicy 抛出的拒绝异常；确认调用方能返回明确的繁忙/降级结果。', '用 JFR 或线程转储观察阻塞任务和线程名；不要通过线上压测制造线程耗尽。'],
    pitfalls: ['线程池参数 8/16/500 只是示例值，不能直接视为生产容量。', '无界队列可能不断积压任务，使 maxPoolSize 无法按预期扩容并造成延迟或内存问题。', 'AbortPolicy 会抛出 RejectedExecutionException；提交方要捕获并设计可观测的降级。', 'CompletableFuture 的阻塞任务要显式传入独立 Executor，避免占用公共 ForkJoinPool。', '线程池只约束单实例，集群全局限制需结合网关、消息队列或分布式配额。'],
    exercises: ['用 CPU 密集计算和 IO 等待两类任务分别压测，比较吞吐、P95、队列等待和 CPU；解释最合适的线程数为何不同。', '增加一个独立线程池并按下游连接配额限制并发，说明线程数为何不能超过数据库可承受范围。', '设计线程池拒绝后的 HTTP 响应、告警和重试规则；说明哪些操作可以安全重试以及需要什么幂等保障。'],
  },
  logging: {
    files: ['backend/form-service/src/main/java/com/learning/cloud/controller/OperationLogController.java', 'backend/form-service/src/main/java/com/learning/cloud/service/impl/OperationLogServiceImpl.java', 'backend/form-service/src/main/java/com/learning/cloud/entity/OperationLog.java', 'frontend/apps/web-antd/src/views/learning/module.vue'],
    verify: ['完成一次下单，在当前页面的日志表格按用户或操作关键词查找业务审计记录。', '翻页、按用户或操作关键词搜索并核对 total。', '使用无 user:list 权限的账号调用 GET /api/logs，确认返回 403。'],
    pitfalls: ['日志不能泄漏认证凭证。', 'traceId 需要跨 Gateway 和 Feign 传递，单服务生成不足以串链路。'],
    exercises: ['为订单状态变更增加结构化日志字段：orderNo、fromStatus、toStatus、eventId、traceId。', '定义一条 RBAC 管理审计日志需要记录哪些字段。'],
  },
  deploy: {
    files: ['frontend/Dockerfile', 'frontend/Dockerfile.dockerignore', 'frontend/apps/web-antd/.env.production', 'frontend/deploy/default.conf.template', 'compose.yaml', 'deploy/k8s/frontend.yaml', 'backend/gateway-service/Dockerfile'],
    verify: ['在仓库根目录运行 docker compose --env-file backend/.env --profile frontend config，确认可选 frontend 服务的构建上下文、3000:8080 端口与 API_UPSTREAM。', '执行 docker compose --env-file backend/.env --profile frontend up -d --build frontend；访问 http://localhost:3000，确认静态页面可加载。', '确保 Gateway 正在 IDEA 监听 8081；从浏览器登录/查询列表，确认容器 Nginx 将 /api 请求转发到 host.docker.internal:8081。', '运行 docker compose --profile frontend logs -f frontend；检查 Nginx 启动、SSE 缓冲关闭和 /healthz 健康检查。', '构建带版本号的镜像并 push 到 Registry；服务器 pull 后启动。检查页面、静态资源、API、头像上传和 AI SSE。', 'K8s apply 前替换 deploy/k8s/frontend.yaml 的镜像名；apply 后用 kubectl rollout status、get pods,svc,ingress 和 describe pod 检查就绪与镜像拉取。'],
    pitfalls: ['Docker image 不会“挂载到宿主机”；bind mount 映射的是宿主机目录/文件，named volume 是 Docker 管理的数据目录。', '生产不要挂载本机源码或 dist 覆盖镜像内容；这会让部署依赖特定服务器路径并削弱版本不可变性。', '容器内 localhost 指容器自身；IDEA Gateway 用 host.docker.internal，Compose 网络里的 Gateway 用 gateway-service:8081。', 'K8s Pod 不能默认访问开发机的 host.docker.internal；API_UPSTREAM 必须是集群 Service DNS 或网络可达的公网/内网域名。', '私有镜像仓库需创建同命名空间的 imagePullSecret；切换 tag 后确认 imagePullPolicy 和 rollout 结果。'],
    exercises: ['把 Compose 中 FRONTEND_API_UPSTREAM 改为 gateway-service:8081，并解释容器 DNS 与宿主机地址的区别。', '只读挂载 Nginx 配置到测试容器，对比 bind mount 与把配置 COPY 进镜像的发布差异。', '为 K8s Ingress 增加 HTTPS 域名和证书，部署两个副本并完成一次版本更新与回滚。'],
  },
  'ai-rag': {
    files: ['backend/gateway-service/src/main/resources/application.yml', 'backend/account-service/src/main/java/com/learning/cloud/controller/MenuController.java', 'backend/ai-service/src/main/java/com/learning/cloud/controller/AiChatController.java', 'backend/ai-service/src/main/java/com/learning/cloud/service/AiChatService.java', 'backend/ai-service/src/main/java/com/learning/cloud/vo/ChatSourceVo.java', 'backend/ai-service/src/main/java/com/learning/cloud/service/RagContextService.java', 'backend/ai-service/src/main/resources/schema.sql', 'backend/knowledge-service/src/main/java/com/learning/cloud/controller/KnowledgeController.java', 'backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeIngestionService.java', 'backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeMaintenanceService.java', 'backend/knowledge-service/src/main/java/com/learning/cloud/config/KnowledgeQueueConfig.java', 'backend/knowledge-service/src/main/resources/schema.sql', 'frontend/apps/web-antd/src/views/examples/ai/chat.vue', 'frontend/apps/web-antd/src/views/examples/ai/knowledge.vue'],
    verify: ['GET /api/knowledge/connection 显示 configured 字段但绝不返回密钥。', '本机测试过 Gateway 转发到 knowledge-service，未登录为 401；公网 URL 指向 127.0.0.1 时返回 400。', '配置 Dify 后上传文档，观察 QUEUED→PROCESSING→INDEXING→SUCCEEDED；Rabbit 重试失败最终进入 DLQ。', '设置 DIFY_DATASET_IDS 和 Knowledge API Key 测试命中；低于 RAG_MIN_SCORE 时检查 Tavily 来源和网页 URL。', '停止回答保存部分内容；继续生成；编辑旧问题后切换新旧分支验证历史不覆盖。', '用授权微博测试只拉近一个月、重复 postId 不创建新任务、过 90 天后删除 Dify document。'],
    pitfalls: ['Dify Chat Key、Dify Knowledge Key、Tavily Key 作用不同；都只配置在服务端。', '图片导入需要已发布且启用图片输入的 Dify 视觉 Chatflow，并配置 DIFY_CHAT_API_KEY；未配置时任务会失败，不会假报成功。', '网页抓取要防 SSRF、限制重定向/响应大小/超时；微博只能接授权接口，不能抓 cookie 或登录页。', '外部 API 不可用时要显示任务/检索错误；不要伪造答案或把 indexing 任务直接标记成功。'],
    exercises: ['给检索到的引用加来源持久化和消息详情展示，并比较 cosine score threshold 对 precision/recall 的影响。', '将最近消息窗口升级成可配置 token 预算与滚动摘要，并测试编辑分支的摘要边界。', '给 Rabbit DLQ 页面增加失败原因、重放和审计权限。'],
  },
};

