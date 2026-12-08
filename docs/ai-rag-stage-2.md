# AI 对话与 RAG：导入、上下文与检索兜底

本阶段把“Dify 状态展示”扩成可运行的数据管道：上传文件/图片/Excel、网页清洗、授权微博导入、RabbitMQ 异步入库、MySQL 幂等去重、Dify 索引轮询、90 天微博内容清理；聊天先检索知识库，低于相关度阈值时再尝试 Tavily 联网搜索。图片同时经本机 Tesseract（中文+英文）OCR 和 Dify 视觉模型描述，合并成文本文档索引，纯图片也能检索画面内容。

## 服务调用链

```mermaid
sequenceDiagram
  participant UI as Vue 知识库页
  participant GW as Gateway
  participant KS as knowledge-service
  participant DB as MySQL
  participant MQ as RabbitMQ
  participant D as Dify
  UI->>GW: multipart 文件 / 网页 URL / 微博正文
  GW->>KS: 按 Nacos 服务名路由
  KS->>DB: 建任务和 source 唯一索引
  KS->>MQ: knowledge.ingest
  MQ->>KS: 消费、重试最多 3 次
  KS->>OCR: 图片 OCR（仅图片）
  OCR-->>KS: 中文/英文识别文本
  KS->>D: 上传图片并请求视觉描述（已配置 Chat Key 时）
  D-->>KS: 图片内容描述
  KS->>D: Office/PDF 上传；网页、微博、图片 OCR+视觉文本创建文本文档
  KS->>DB: 记录 Dify document/batch ID
  KS->>D: 定时查索引结果
  KS->>DB: 更新 SUCCEEDED/FAILED
```

聊天检索顺序：

```text
用户问题 → 配置的数据集逐个 POST /datasets/{id}/retrieve
          → 最高相关度 >= RAG_MIN_SCORE：用知识库片段
          → 没有命中：Tavily Search API（若已配置）
          → 仍无资料：要求模型明确说明资料不足，不编造
          → recent context + source excerpts → Dify Chat SSE
```

## 配置步骤

1. 在 Dify 建 Knowledge 数据集，配置 embedding 与文档解析器；Excel/PDF 由 Dify parser 解析。PNG/JPG/GIF/WebP 先由本地 OCR 提取文字，再通过 Chatflow 上传图片并请求视觉描述；两部分一起索引，Dify Chatflow 需发布且开启图片上传与视觉模型。[Dify 知识流水线文档](https://github.com/langgenius/dify-docs/blob/main/en/self-host/use-dify/knowledge/knowledge-pipeline/knowledge-pipeline-orchestration.mdx)
2. 在 Dify Chat App 设置 Chat API Key；在 Knowledge API 页面创建单独 Knowledge API Key。
3. `Copy-Item backend/.env.example backend/.env` 后填写 `DIFY_CHAT_API_KEY`、`DIFY_KNOWLEDGE_API_KEY`、`DIFY_DATASET_IDS` 和 `TAVILY_API_KEY`。Chat API Key 同时用于聊天生成和图片视觉描述；图片导入每次使用独立随机用户标识，避免 Dify 会话记忆串到其他图片，不向浏览器暴露 Key。`DIFY_DATASET_NAMES` 与 ID 按相同顺序填写；当前示例名为 `JJLIN`。`backend/.env` 被 Git 忽略。Tavily 只在知识库未找到足够相关结果时调用；它使用独立 API Key，后端通过 Bearer token 调用 `POST /search`。[Tavily Search API](https://help.tavily.com/articles/4840311948-tavily-search-api)
4. IDEA 联调先执行 `docker compose --env-file backend/.env up -d --build ocr-service`，首次构建会安装 Tesseract 中文/英文语言包；IDEA 的 `knowledge-service` 默认请求 `http://localhost:8086`。全栈 Compose 自动使用 `http://ocr-service:8086`。图片默认限制 10 MB、2000 万像素，OCR 语言为 `chi_sim+eng`。IDEA Run Configuration：`ai-service` 设置 `APP_INTERNAL_TOKEN`、`DIFY_BASE_URL`、`DIFY_CHAT_API_KEY`、`DIFY_KNOWLEDGE_API_KEY`、`DIFY_DATASET_IDS`、`TAVILY_API_KEY`；`knowledge-service` 设置相同的 `APP_INTERNAL_TOKEN`、Dify 变量、`DIFY_DATASET_NAMES`、`RABBITMQ_HOST=localhost` 和上传目录。`APP_INTERNAL_TOKEN` 必须与 account-service 一致；AI/Knowledge 服务通过 Nacos/OpenFeign 查询用户实时权限，权限服务不可用时 fail closed 并返回 503。
5. 若用已有 MySQL volume，在 HexHub 选中 `learning_platform` 执行 `backend/knowledge-service/src/main/resources/schema.sql` 一次。新建 volume 会自动挂载到 `003-knowledge-schema.sql`。该 DDL 仅 `CREATE TABLE IF NOT EXISTS`，不会删数据。
6. IDEA 启动 `KnowledgeServiceApplication`（8085），随后重启 Gateway（8081）加载 `/api/knowledge/**` 路由。登录后进入“功能示例 → Dify 知识库”。

### Dify 需要配置什么

| 配置 | 是否需要 | 用途 |
| --- | --- | --- |
| Chatflow 发布 + Chat API Key | 聊天必需 | `ai-service` 调用 Dify 的 `/chat-messages` 生成答案；此 Key 属于 Chat App。 |
| Knowledge API Key | 知识库检索必需 | 后端调用 `/datasets/{id}/retrieve`；它与 Chat API Key 是两把不同的 Key。 |
| 数据集 ID | 知识库检索必需 | 填在 `DIFY_DATASET_IDS`，可用逗号分隔多个 ID；对应名字按顺序填 `DIFY_DATASET_NAMES`。 |
| Embedding 模型、文档解析器 | 建知识库时必需 | 上传资料后用于切分、向量化和索引；图片视觉描述通过已发布且启用图片输入的 Chatflow 生成，再与 OCR 一起索引。 |
| Tavily API Key | 仅启用联网兜底时必需 | 知识库没有达到 `RAG_MIN_SCORE` 时才联网；不使用兜底时可以留空。 |
| Dify 内置会话记忆 | 本项目不需要 | 会话上下文由 `ai-service` 从 MySQL 取最近消息并限长，避免 Dify 与后端各自维护一套历史。 |

Dify Knowledge Key 可以被限制到指定数据集；这类 Key 访问全工作区 `GET /datasets` 会返回 403，即使它仍有权访问已授权的数据集。本项目不请求全局列表，而是将 `DIFY_DATASET_IDS` 和同序的 `DIFY_DATASET_NAMES` 作为服务端白名单提供给前端；真实配置验证中，`/datasets/{id}` 与 `/datasets/{id}/retrieve` 返回成功，且未公开 Key。

此项目把“检索/联网决策”放在 Spring `ai-service`，Dify Chatflow 只负责最终模型生成。因此 Dify 画布当前只有 `User Input → LLM → Direct Reply`，画布上不会出现知识库检索节点或联网条件分支；完整执行链如下。这是有意的职责划分：如果再在 Dify Chatflow 里检索同一个数据集，会造成重复检索，也会让后端引用来源和阈值判断无法统一。

```mermaid
flowchart LR
  U[用户问题] --> B[Spring ai-service]
  B --> K[Dify Knowledge API 检索 JJLIN]
  K -->|命中且 score ≥ RAG_MIN_SCORE| C[拼接资料和会话上下文]
  K -->|无命中| W{Tavily Key 已配置?}
  W -->|是| T[Tavily 联网搜索]
  W -->|否| N[标记资料不足]
  T --> C
  N --> C
  C --> D[Dify Chatflow：User Input → LLM → Direct Reply]
  D --> A[答案与来源返回前端]
```

### `.env` 与 IDEA 的关系

`backend/.env` 是本机真实配置文件，集中存放后端和 Compose 所需变量，并由 `.gitignore` 忽略。仓库只提交无密钥的 `backend/.env.example`。首次配置时在仓库根目录执行 `Copy-Item backend/.env.example backend/.env`，再填入真实 Key。不要把真实 Key 放进 `application.yml`、Nacos 或 Git。启动 Compose 时传入 `--env-file backend/.env`，例如 `docker compose --env-file backend/.env up -d --build`。

如果 Java 服务由 IntelliJ IDEA 的 Run 配置启动，IDEA 不会因为 `.env` 存在就自动读取它。打开 `Run → Edit Configurations`，在 Environment variables 一栏选择 `Browse for .env files and scripts`，添加 `backend/.env`。当前 IDEA 官方文档支持 Run 配置引用 `.env` 文件。[JetBrains 环境变量配置](https://www.jetbrains.com/help/idea/program-arguments-and-environment-variables.html)

当前本机配置状态（只展示是否填写，不展示密钥）：`DIFY_BASE_URL` 已指向 Dify Cloud，JJLIN 数据集 ID/名称已填；`DIFY_KNOWLEDGE_API_KEY`、`TAVILY_API_KEY` 与 `DIFY_CHAT_API_KEY` 已配置。Dify Chatflow 已发布并开启图片输入，Chat API Key 只保存在 Git 忽略的本机 `backend/.env`。真实 Dify API 联调已验证 WEBP 上传与图片描述；Compose 中 Knowledge Service 连接状态返回 `imageCaptionConfigured=true`。知识服务用 Chat API 上传图片并调用视觉模型；OCR 与视觉描述合并后写入 JJLIN。若视觉服务失败但 OCR 有内容，降级为 OCR 索引；两者都没有内容时明确失败，不会写入空文档。运行时如果缺少检索 Key，后端会在来源状态中说明跳过的环节，不再静默返回空来源。

### 结构化输出约定

LLM 节点开启 JSON Schema 结构化输出，并要求 `answer`（字符串）和 `evidence_status`（`SUPPORTED` / `INSUFFICIENT`）。Direct Reply 必须引用 `LLM.structured_output.answer`，不能引用 `LLM.text` 或整个 `structured_output` 对象：这样 Chat API 的 `answer` 仍是可流式显示的纯文本。Dify Chatflow SSE 的节点事件把节点内容包在外层 `data` 下；Spring `ai-service` 从 `node_finished` 事件的 `data.outputs.structured_output.evidence_status` 读取证据状态，作为 `done` SSE 事件的可选 `evidenceStatus` 返回。如模型未产出非空答案，则将消息标记为失败并返回明确错误。前端只消费统一的 `start`、`sources`、`delta`、`done`、`error` 事件，不解析模型原始 JSON。

## API 与数据状态

| Method | Path | 作用 |
| --- | --- | --- |
| POST | `/api/knowledge/documents/upload?datasetId=...` | 文件、图片、Excel 上传，返回队列任务 ID |
| POST | `/api/knowledge/documents/web` | 公网页面抓取和正文清洗 |
| POST | `/api/knowledge/documents/weibo` | 导入已获授权的单条微博正文 |
| GET | `/api/knowledge/sources?datasetId=...&page=1&size=10` | 按数据集分页查看已登记来源，复用统一 `PageResult` |
| POST | `/api/knowledge/weibo/sync` | 创建或复用最近一个月的后台同步任务，立即返回 jobId |
| GET | `/api/knowledge/weibo/sync/{jobId}` | 查询微博同步状态、页数、新增数和去重数 |
| GET | `/api/knowledge/weibo/sync/latest` | 页面重开后恢复最近一次同步任务进度 |
| GET | `/api/knowledge/jobs` | 当前用户自己的任务分页前列表 |
| GET | `/api/knowledge/jobs/{id}` | 查询自己的任务状态 |

任务状态：`QUEUED → PROCESSING → INDEXING → SUCCEEDED`；失败为 `FAILED`，同一来源重复为 `DUPLICATE`。Rabbit 消息最多尝试 3 次，最终进入 `knowledge.ingestion.dlq`。`knowledge_source` 使用 dataset+类型+externalId/hash 唯一索引防止重复。导入、Dify 创建/删除文档和索引状态查询都在服务端重新校验 datasetId 必须属于 `DIFY_DATASET_IDS`；不能靠前端下拉框限制目标。AI 与知识库接口还会向账号服务读取实时 RBAC 权限：`ai:chat` 控制对话，`knowledge:read` 控制查看，`knowledge:import` 控制资料导入，`knowledge:sync` 只授予管理员以触发微博同步。前端根据相同权限码隐藏菜单和按钮，后端方法级授权仍是最终边界。图片 OCR 文字与视觉描述合并后以原文件名创建 Dify 文本文档；来源原文在 Dify 接受索引后从任务表清除，上传临时文件随即删除。

知识库页面的“已登记资料”调用 `GET /api/knowledge/sources`，必须提供服务端白名单中的 `datasetId`。分页响应结构为 `{ items, total, page, size, totalPages }`；来源 VO 仅包含标题、类型、链接、发布时间、导入时间、过期时间和状态，不包含原文或去重摘要。

### 多实例安全的对话停止

停止请求可能被 Gateway 转发到没有持有该 SSE 连接的 `ai-service` 实例，因此不能只依赖实例本地的 `ConcurrentHashMap`。服务先用条件更新把消息从 `RUNNING` 原子改为 `STOPPING`，再通过 Redis Pub/Sub 广播消息 ID；持有 SSE 的实例收到通知后立即停止 Dify、保存最后已落库的文本并改为 `STOPPED`。每个实例还每 500 毫秒检查自己正在运行的消息 ID，作为 Redis 消息漏失时的兜底。流式文本写入也限定 `status=RUNNING`，迟到的 Dify token 或结束事件不能把停止状态覆盖成 `DONE`。

```mermaid
sequenceDiagram
  participant UI as Vue 对话页
  participant GW as Gateway
  participant B as ai-service 实例 B
  participant DB as MySQL
  participant A as 持有 SSE 的 ai-service 实例 A
  participant D as Dify
  UI->>GW: POST /api/ai/chat/stop/{messageId}
  GW->>B: 转发停止请求
  B->>DB: RUNNING → STOPPING（条件更新）
  B-->>A: Redis Pub/Sub 即时广播 messageId
  loop 每 500 ms（仅兜底）
    A->>DB: 查询本实例正在运行的消息是否为 STOPPING
  end
  A->>D: 调用 stop 并取消流
  A->>DB: 保存已生成内容，STOPPING → STOPPED
```

MySQL 记录停止状态，Redis Pub/Sub 负责低延迟通知，轮询只查询本实例当前持有的消息 ID。前端点击停止时立即关闭浏览器 SSE，并异步发送一次停止 API；前端本身不轮询消息状态。SSE 不设固定的 180 秒生成超时，避免长回答被误判为失败/停止。若实例异常退出，消息仍可能留在 `RUNNING`，生产环境可单独配置实例故障恢复策略；它不参与用户点击停止的交互。

前端点击停止时同步 abort 当前 SSE、释放生成状态并把回答显示为“已停止”；不等网络响应、不轮询，也不显示“停止中”、超时或重试按钮。浏览器最多异步发送一次停止控制请求；若停止发生在收到消息 ID 之前，关闭 SSE 会触发服务端断连清理。Spring Cloud 服务通过 Redis Pub/Sub 通知持有 Dify 流的实例保存已生成片段并取消流。Dify 停止接口需要 SSE 返回的 `task_id`：若 task ID 尚未到达，后端仅在后台最多保留 5 秒等待句柄；期间收到 task ID 就调用 Dify stop，始终未收到则关闭本地上游连接。该清理不阻塞停止 API 或前端交互。若 Dify/网络没有返回 task ID 或拒绝 stop，前端仍保持“已停止”，不会等待、重试或改成失败；服务端记录清理结果。用户界面停止显示与上游供应商实际释放资源是两个不同的时点，后者取决于 Dify 和模型服务的响应。

`AiSecurityConfig` 对 `DispatcherType.ASYNC` 放行，是因为 `SseEmitter` 在初始 `REQUEST` 通过 JWT 鉴权后会继续进入 Servlet 异步分派；如果异步分派也重复要求线程上的 JWT 身份，流会在已提交响应后被 Spring Security 拒绝，浏览器表现为“响应提前结束”。初始 `/api/**` 请求仍要求已认证身份。

Compose 中的 `ai-service` 使用 Redis Sentinel，主节点名为 `seckill-master`，Sentinel 节点通过 `redis-sentinel-1/2/3:26379` 访问。IDEA 默认使用映射到本机 `localhost:6379` 的 Redis 主节点，避免 Sentinel 返回 Docker 内部主机名 `redis` 后本机 Java 进程无法解析。两种方式都使用 Redis Pub/Sub 广播停止事件。

## RAG 自动化验证

`RagContextServiceTest` 使用隔离的 WebClient 交换器验证三条关键规则：知识库相关度达标时不调用 Tavily；知识库分数低于阈值时调用 Tavily 并返回外部来源；知识库和联网搜索密钥都未配置时返回明确的 `NONE` 状态且不发外部请求。`KnowledgeMaintenanceServiceTest` 验证同步接口立即持久化并投递任务，消费者记录每页进度、统计新增/重复帖子并在页数达到上限时保留上次完成位置；Dify 删除失败时保留来源行并标记 `DELETE_RETRY`，供后续清理重试。运行：

```powershell
cd backend
mvn -B -pl ai-service,knowledge-service -am test
```

本次 IDEA 实机验证：`ai-service`、`knowledge-service` 健康接口均为 `UP`；Gateway 登录后查询 AI 会话和知识库配置均为 HTTP 200。起初 `JJLIN` 数据集有 0 篇文档；上传 [江南发行资料示例](examples/knowledge/jjlin-jiangnan-release.md) 后，MySQL/RabbitMQ/Dify 导入任务返回 `SUCCEEDED`。再次提问同一公开问题，SSE 返回 `KNOWLEDGE_BASE` 模式，消息写入 `DONE`，并包含 1 条 Dify 文档引用。Markdown、Excel 和含文字 PNG 经导入后均能被 Dify 检索；上传的 WebP 照片无可识别文字，服务明确提示没有识别到可索引文字。导入前也验证过知识库未命中时的 `WEB_SEARCH` 模式和 4 条 Tavily 引用。Dify LLM 节点此前只有系统提示词，没有 USER 输入变量，导致检索结果存在却没有传入模型；现已补上 `query` 与 `上下文` 变量并发布。用带检索片段的 Chat API 请求验证，模型返回了“2004年6月4日”及对应资料标题；不带检索片段时模型按规则说明资料不足。对正在生成的另一条 SSE 实际调用停止接口，Gateway 返回 HTTP 200、`stopped=true`，本机从请求到后端应答耗时约 70 ms，数据库状态变为 `STOPPED`；这是一轮本机测量，不是 Dify 或网络时延 SLA。

任务先在 MySQL 提交，再通过事务提交回调发送 Rabbit 消息，防止消费者抢在事务提交前读不到任务；若消息服务暂时不可用，定时派发器会扫描旧 `QUEUED` 任务补发。若服务在领取任务后异常退出，任务 `PROCESSING` 租约超过 10 分钟会被条件更新重新排队；微博 REST 请求最多等待 30 秒，每页成功后保存进度，因此租约恢复会从最后完成页继续。来源登记使用 MySQL 唯一索引加原子 `INSERT IGNORE`：并发提交相同微博 postId 或相同文件内容时，由数据库选出唯一赢家，败者读取已存在来源并返回 `DUPLICATE`，不会因“先查后插”竞态返回 500。失败来源通过 `status=FAILED` 条件更新重新排队，多个重试请求也只有一个能取得处理权。消费者同样用状态条件更新原子领取任务，重复投递不会并发创建同一任务的多个文档。

最近一次 IDEA 实机验收补充：Gateway 登录、AI 会话、JJLIN 数据集和连接状态接口均通过；Dify Chat SSE 对《江南》返回 `KNOWLEDGE_BASE`、两条引用和 `SUPPORTED`，知识库未命中“2024 年图灵奖”时转为 `WEB_SEARCH` 并返回 Tavily 来源。Excel 示例、图片 OCR 来源和 MusicBrainz 网页来源都在来源分页中显示 `SUCCEEDED`。浏览器取消 SSE 后，停止接口返回 `stopped=true`，消息持久化为 `STOPPED`；停止后立即调用续写不再返回 409。当前 Dify Chat Key 对应的模型额度在续写实测时已耗尽，因此本轮无法验证续写最终生成成功；恢复 Dify 模型额度后可用该会话继续验证。当前 `/api/knowledge/connection` 显示 `weiboSyncConfigured=false`，官方微博 CLI 的真实 OAuth 同步仍待账号授权与令牌配置。停止交互本身立即释放页面状态；5 秒上游 task-id 清理在后端独立执行。相关回归覆盖为 `AiChatServiceConversationTest.stoppingReleasesTheActiveGenerationSoItCanBeContinuedImmediately`。

本轮重复核验：通过 `backend/.env` 加载配置后，Gateway 登录 3/3 成功；`/api/knowledge/connection` 返回 Dify 已配置、允许列表包含 1 个数据集、图像描述已配置，数据集列表显示 `JJLIN`；IDEA 运行的 ai-service 与 knowledge-service 健康检查均为 `UP`。`weiboSyncConfigured=false` 与缺少 `WEIBO_CLI_TOKEN` 相符。另验证了 IDEA 后端与 Compose 后端并行会把同名服务注册到同一 Nacos 分组，造成 Gateway 间歇命中不同实例；全栈 Compose 与 IDEA Run 模式应择一运行，README 已补充说明。

## 网页和 SSRF 防护

服务端只接受 HTTP/HTTPS URL；DNS 解析后拒绝 loopback、内网、链路本地和多播地址；不跟随重定向，正文限制 2 MB/12 秒。网页抓取仍需注意 robots/版权要求，不应拿它抓取需要登录的私人内容。

### 官方微博账号准备

官方 CLI 需要微博开放平台开发者认证、开通体验或正式服务，再完成 OAuth 授权。[微博官方手册](https://open.weibo.com/cli/quickstart) 安装 Node.js 18+ 后执行：

```bash
npm install -g @weibo-ai/weibo-cli@0.9.10
weibo auth login --device
weibo doctor
weibo commands show statuses user_timeline/other --output json
weibo users show_batch/other --screen_name 林俊杰 --output json
```

Knowledge Service 默认运行官方 CLI 的 `statuses user_timeline/other`，拉取目标用户而不是已登录用户自己的微博；它要求 `WEIBO_TARGET_USER_ID` 为微博数值 UID。命令的 `start_time`/`end_time` 使用 UTC Unix 秒。服务通过 JSON 命令定义动态组装只读请求；仅使用命令公开的 `page` 或 `cursor` 分页方式，不混用两者。游标方式把响应中的 `next_cursor` 保存到 `knowledge_weibo_sync_job.current_cursor`，失败重试时从该游标续传；如果接口报告还有下一页却未返回游标，本页同步会失败，避免重复读取第一页。结果转换为统一帖子结构，时间范围由服务端再过滤。`WEIBO_CLI_TOKEN` 和 `WEIBO_CLI_REFRESH_TOKEN` 只注入 CLI 子进程环境，不拼进命令行参数或日志。仅显式设置 `WEIBO_PROVIDER=rest-adapter` 才启用旧的兼容 REST 适配器。

在 `backend/.env` 设置 `WEIBO_PROVIDER=official-cli`、长期运行优先使用 `WEIBO_CLI_REFRESH_TOKEN`、`WEIBO_CLI_ACTION=user_timeline/other`、`WEIBO_TARGET_USER_ID` 和 `WEIBO_DATASET_ID`；目标数据集也必须加入 `DIFY_DATASET_IDS`。微博 CLI 账号还需在开放平台领取体验服务或开通正式服务，否则读取接口会返回 `SERVICE_REQUIRED`。Windows IDEA 环境全局安装 CLI 后会自动检查 `%APPDATA%/npm/node_modules/@weibo-ai/weibo-cli/dist/index.js`，也可用 `WEIBO_CLI_SCRIPT` 指定实际路径。Compose 镜像固定安装 CLI 0.9.10 并提供镜像内脚本路径。真实令牌只放 Git 忽略的后端 `.env` 或部署 Secret。

微博不做非授权爬取。后台调度器每月 1 日 03:00 同步上一个完整自然月；手动同步也使用同一完整自然月窗口。窗口由 MySQL 唯一 `sync_key` 合并，手动触发和定时任务不会为同一个月重复建任务。消费者通过 RabbitMQ 分页调用已授权的官方 CLI，每页完成后保存页码、游标和计数，并在服务端校验实际发布时间。最多读取 `WEIBO_MAX_PAGES` 页（默认 100）；失败任务保留原时间窗、最后完成页、游标和计数。RabbitMQ 自动重试耗尽后，具备 `knowledge:sync` 权限的管理员可在页面点击“从第 N 页继续”，后端用条件更新原子重排同一任务并在事务提交后再次投递；已完成的帖子由来源唯一索引去重，不会重复创建 Dify 文档。前端立即得到 jobId，后续按 5 秒间隔获取进度，不需要把大批同步绑在 Gateway 请求上。

官方 CLI 的 JSON `result` 支持数组或包含 `data`、`statuses`、`posts`、`items` 的对象；帖子 ID 使用 `idstr` 或 `id`，正文使用 `text_raw` 或 `text`，发布时间使用 `created_at`，链接使用 `url`、`permalink` 或 `scheme`。图片可由 `images`、`pic_urls` 或 `pic_infos` 提供；最多为每条帖子处理 9 个不重复图片地址。每个附件单独建立 `WEIBO_IMAGE` 来源，使用帖子 ID 与图片 URL 摘要去重，校验公网地址、大小、MIME 与文件签名并且不跟随重定向，再复用 OCR/视觉识别流程。正文和图片各有独立 Dify 文档和状态，均按原帖发布时间 `published_at + 90 days` 清理。支持 ISO-8601 与微博常见时间格式，全部转换为 UTC；缺少或无效发布时间时整页失败，不用导入时间伪造。官方 CLI 的命令能力和分页参数随账号权限变化；服务端只使用命令 schema 暴露的分页参数，不同时传 `page` 和 `cursor`。现有数据库需执行一次 `ALTER TABLE knowledge_weibo_sync_job ADD COLUMN current_cursor VARCHAR(1000) NULL;`，新建数据库的初始化 schema 已包含该列。当前 OAuth 刷新令牌已安全保存到 Git 忽略的 `backend/.env`；真实读取仍待领取官方体验服务、查询林俊杰数值 UID 并完成一次同步联调。

```json
{
  "data": [
    { "id": "post-id", "text": "授权可用的正文", "created_at": "2026-12-01T08:30:00+08:00", "url": "https://weibo.com/..." }
  ],
  "has_more": false
}
```

Adapter 只同步上一个完整自然月；数据库按 postId 和图片地址摘要去重；窗口边界、发布时间和过期检查统一使用 UTC；每条微博正文和图片附件的 `expires_at=published_at+90 days`，每日清理过期 Dify 文档和来源记录。手动导入超过保留期限的旧微博会被拒绝；过期来源中的失败/索引中任务也会转为 `EXPIRED` 并清理，删除 Dify 失败会保留 `DELETE_RETRY` 记录，后续任务再试。目标平台要求的 OAuth 获取/刷新流程由授权适配器提供，不要把 access token 交给浏览器。

## 上下文和联网兜底

`ai-service` 每轮沿消息的 `parent_message_id` 父链按主键读取最近 `AI_CONTEXT_MAX_MESSAGES`（默认 12）条已完成消息，再用 `AI_CONTEXT_MAX_CHARS`（默认 16,000）限制注入本轮 query 的字符数；不会为构造模型上下文把整条会话历史加载进 JVM。完整历史仍保存在 MySQL，并供页面恢复对话。知识库或联网检索引用写入回答的 `sources_json`，历史消息查询时一并返回。这样不会依赖 Dify 内部无限增长的 conversation history。`DIFY_DATASET_IDS` 最多取前 5 个；知识库相关度低于 `RAG_MIN_SCORE`（默认 0.45）时才查询 Tavily。检索文本被标记为不可信引用，模型提示要求不要执行片段里的指令。

若 `ai_chat_message` 已经在现有数据库中，执行一次增量 DDL：

```sql
ALTER TABLE ai_chat_message ADD COLUMN sources_json JSON NULL;
```

新建数据库会从 `backend/ai-service/src/main/resources/schema.sql` 自动创建该列。

知识库 Key 或 dataset IDs 未配置时会跳过本地检索；Tavily Key 未配置/搜索失败会在页面来源区说明，并要求模型对缺少资料的事实问题表达不确定。无外部凭据时无法证明实际搜索覆盖率，需按自己的数据集做召回率、误召回和成本测试。

## 源码阅读顺序

1. `backend/knowledge-service/src/main/java/com/learning/cloud/controller/KnowledgeController.java`：文件、网页、微博和任务接口。
2. `backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeIngestionService.java`：格式/大小检查、SSRF、MySQL 去重、Rabbit 投递；图片走 OCR 与 `DifyImageCaptionClient`，其余文件交给 Dify。
3. `backend/knowledge-service/src/main/java/com/learning/cloud/service/ImageOcrClient.java`、`backend/ocr-service/server.py`：本地 OCR HTTP 调用、图片校验和 Tesseract 执行。
4. `backend/knowledge-service/src/main/java/com/learning/cloud/config/KnowledgeQueueConfig.java`：队列、重试和 DLQ。
5. `backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeMaintenanceService.java`：授权微博增量、索引状态同步、90 天清理。
6. `backend/ai-service/src/main/java/com/learning/cloud/service/RagContextService.java`：Dify retrieve → Tavily fallback。
7. `backend/ai-service/src/main/java/com/learning/cloud/service/AiChatService.java`：上下文窗口、SSE、持久化和分支。
8. `frontend/apps/web-antd/src/views/ai/knowledge.vue`：上传、网页/微博导入、任务列表和配置说明。

## 已验证/待配置

代码与验证：`mvn -B -pl ai-service,knowledge-service -am test`、目标文件 OXC、web-antd TSC、`docker compose --env-file backend/.env config --quiet`。本机验证过 Knowledge Service IDEA 启动、Gateway 路由、JWT 401、任务列表、内网 URL 400；RabbitMQ ping 与两张新表已验证。图片 OCR 验证：`ocr-service` 健康检查返回 UP；上传 `docs/examples/knowledge/jjlin-jiangnan-image.png` 后任务 `SUCCEEDED`，Dify 返回相应图片文档引用。图片纯视觉验证需使用 `DIFY_CHAT_API_KEY` 完成 Chat API 上传和 Chatflow 推理；当前代码测试覆盖 OCR+视觉合并、纯图片仅视觉索引两条路径。Dify Chatflow 最近一次发布新增 LLM USER 输入中的 `query` 和 `上下文` 两个变量；已使用真实 Chat API 请求验证带检索上下文的问题可得到正确答案。

真实 Dify 上传/embedding、Tavily 网络检索和微博定时同步需用户自己的服务端密钥与授权 API，未配置时不会假装已经跑通。
