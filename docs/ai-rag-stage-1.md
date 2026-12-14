# AI 对话与 RAG：阶段一

本阶段建立服务边界、动态菜单、Dify 连接契约，以及可持久化的对话/分支/消息结构。浏览器只连 Gateway；聊天密钥和知识库密钥只在后端服务环境变量中。

## 服务结构

```text
Vue 3 页面
  ├─ AI 对话和 Dify 知识库
  └─ Authorization: Bearer <现有登录 JWT>
          ↓
Gateway (8081)
  ├─ /api/ai/**       → ai-service (Nacos 服务名)
  └─ /api/knowledge/**→ knowledge-service (Nacos 服务名)
          ↓
ai-service                       knowledge-service
  ├─ 会话、分支、消息 (MySQL)      └─ 代理 Dify Knowledge API
  └─ Dify Chat API (SSE/RAG)
```

`ai-service` 保存完整消息历史；编辑旧问题会复制其之前的消息到一个新分支，并保留原分支。停止会保留已生成的片段，继续操作创建新的一轮生成。点击停止时，浏览器立即 abort 当前 SSE 请求并结束页面加载态；前端不显示“停止中”或聊天重试按钮。停止状态按 `RUNNING → STOPPING → STOPPED` 写入 MySQL；Redis Pub/Sub 即时通知实际持有 SSE 的实例，MySQL 轮询作为消息漏失时的兜底。服务会立即释放当前回答的生成槽位，Dify 上游的待取消订阅单独保留最多 5 秒以处理晚到的 task id，因此用户可以立即续写，不必等上游清理。这个清理窗口只在后端运行，不延迟页面交互。当前续写通过同一个 Dify 会话并附带前一回答片段继续生成，不是恢复模型内部的 token 状态。

Dify TCP 连接超时由 `DIFY_CONNECT_TIMEOUT`（默认 5 秒）控制。聊天 SSE 不设响应空闲超时：生成可持续多久由模型实际完成或用户主动停止决定。Knowledge retrieve 和 Tavily 查询使用各自 12/15 秒的单次调用上限；向 Dify 发送停止控制信号最多等待 5 秒且不会阻塞浏览器停止操作。

## 配置 Dify

Dify 是独立知识检索/生成系统，不把它的 PostgreSQL、向量库合并进本项目 MySQL。启动 Dify 后：

1. 创建知识库并导入文档，在 Dify Studio 创建 Chat 应用并关联该知识库。
2. 在 Chat 应用中生成 Chat API Key；在知识库 API 页面生成 Knowledge API Key。两者用途不同。
3. IDEA 启动时为 `ai-service` 设置 `DIFY_BASE_URL`、`DIFY_CHAT_API_KEY`、`DIFY_KNOWLEDGE_API_KEY` 和 `DIFY_DATASET_IDS`；为 `knowledge-service` 设置 `DIFY_BASE_URL`、`DIFY_KNOWLEDGE_API_KEY`、`DIFY_DATASET_IDS`、`DIFY_DATASET_NAMES`。Dify Cloud 使用 `https://api.dify.ai/v1`；自建 Dify 才填写本机或服务器可访问的 `/v1` 地址。
4. Compose 部署时从仓库根目录执行 `Copy-Item backend/.env.example backend/.env`，填写密钥和 `DIFY_DATASET_IDS`。该文件位于后端目录且被 Git 忽略；启动 Compose 时使用 `docker compose --env-file backend/.env ...`。Dify Cloud 使用 `https://api.dify.ai/v1`；若自建 Dify 在宿主机运行，Docker Desktop 容器可通过 `http://host.docker.internal/v1` 访问。
5. 打开前端“功能示例 → Dify 知识库”，刷新连接并查看数据集；这里列出后端 `DIFY_DATASET_IDS` 白名单，不要求 Dify Key 具有枚举整个工作区的权限。打开“AI 对话与 RAG”验证 SSE 回答和引用来源。

不要将 API Key 写入 `application.yml`、Vue `.env`、浏览器请求或 Git。缺少密钥时聊天会记录一条失败消息并向页面显示配置说明。

## 表结构和现有数据库

DDL 在 `backend/ai-service/src/main/resources/schema.sql`，包含：

- `ai_conversation`：用户归属、标题和更新时间。
- `ai_conversation_branch`：主分支、编辑分支与 Dify conversation id。
- `ai_chat_message`：用户消息、助手消息、父消息 id、生成状态和内容。

新建 Compose MySQL 卷会通过 `/docker-entrypoint-initdb.d/002-ai-schema.sql` 执行 DDL。若当前 MySQL 已有数据卷，MySQL 不会重放初始化目录；可以用 HexHub 打开该 SQL 文件对 `learning_platform` 执行一次，或在仓库根目录运行：

```powershell
Get-Content -Raw backend/ai-service/src/main/resources/schema.sql | docker exec -i spring-learning-mysql mysql -ulearning -plearning_pass learning_platform
```

脚本使用 `CREATE TABLE IF NOT EXISTS`，重复执行不会删除数据。

## 本阶段的接口

| Method | Path | 用途 |
| --- | --- | --- |
| GET | `/api/ai/conversations` | 当前用户自己的会话列表 |
| GET | `/api/ai/conversations/{id}/branches` | 会话版本/分支 |
| GET | `/api/ai/conversations/{id}/messages?branchId=...` | 读取某个分支的消息 |
| POST | `/api/ai/chat/stream` | 新建/继续聊天，SSE 流式返回 |
| POST | `/api/ai/chat/edit/{messageId}` | 编辑用户消息并创建新分支 |
| POST | `/api/ai/chat/continue/{messageId}` | 续写一条助手回答 |
| POST | `/api/ai/chat/stop/{messageId}` | 停止生成并保存部分回答 |
| GET | `/api/knowledge/connection` | 只返回是否配置，不返回密钥 |
| GET | `/api/knowledge/datasets?page=1&limit=20` | 查询 Dify 数据集 |

所有 `/api/**` 接口都要求现有 JWT 登录，查询、停止和编辑均校验会话所有者。Dify API Key 不依赖浏览器来源或端口；请求仅从服务端持有密钥后发出。

## 源码阅读顺序

1. `backend/gateway-service/src/main/resources/application.yml`：看两个 `lb://` 路由。
2. `backend/account-service/src/main/java/com/learning/cloud/controller/MenuController.java`：看后端动态菜单如何把页面路径交给 Vben。
3. `backend/ai-service/src/main/java/com/learning/cloud/controller/AiChatController.java`：HTTP、DTO、SSE。
4. `backend/ai-service/src/main/java/com/learning/cloud/service/AiChatService.java`：数据归属、分支、Dify 流、停止/续写。
5. `backend/ai-service/src/main/java/com/learning/cloud/mapper/` 和 `entity/`：MyBatis-Plus 表映射。
6. `backend/knowledge-service/src/main/java/com/learning/cloud/service/DifyKnowledgeClient.java`：服务端 API Key 与 Dify Knowledge API。数据集下拉仅由环境变量白名单生成；受限 Knowledge API Key 可直接读取授权数据集，但全局 `GET /datasets` 可能返回 403，因此服务不依赖该接口。
7. `frontend/apps/web-antd/src/views/examples/ai/chat.vue`：对话交互；`src/api/core/ai.ts`：浏览器的 SSE 解析。

## 本阶段验收

```powershell
docker compose --env-file backend/.env config --quiet
cd backend; mvn -B -pl ai-service,knowledge-service -am package -DskipTests
cd ../frontend; pnpm exec oxlint apps/web-antd/src/api/core/ai.ts apps/web-antd/src/api/core/knowledge.ts apps/web-antd/src/views/examples/ai/chat.vue apps/web-antd/src/views/examples/ai/knowledge.vue
pnpm --filter @vben/web-antd typecheck
```

密钥尚未配置时可以验证服务、菜单、鉴权、会话表和明确的“未配置”错误；只有连接实际 Dify Chat 应用并关联知识库后，才会返回真实模型回答和来源引用。
