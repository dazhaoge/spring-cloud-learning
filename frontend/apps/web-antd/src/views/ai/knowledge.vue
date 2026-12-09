<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, shallowRef } from 'vue';
import { useAccess } from '@vben/access';
import {
  Alert,
  Button,
  Input,
  message,
  Pagination,
  Select,
  Table,
  TableColumn,
  Textarea,
  Upload,
} from 'ant-design-vue';

import {
  getKnowledgeConnectionApi,
  getKnowledgeDatasetsApi,
  getKnowledgeJobsApi,
  getKnowledgeSourcesApi,
  getLatestWeiboSyncJobApi,
  getWeiboSyncJobApi,
  importKnowledgeWebsiteApi,
  importWeiboPostApi,
  retryWeiboSyncApi,
  syncWeiboApi,
  uploadKnowledgeFileApi,
} from '#/api/core/knowledge';
import type { KnowledgeConnection, KnowledgeDataset, KnowledgeJob, KnowledgeSource, WeiboSyncJob } from '#/api/core/knowledge';

const connection = shallowRef<KnowledgeConnection | null>(null);
const { hasAccessByCodes } = useAccess();
const datasets = shallowRef<KnowledgeDataset[]>([]);
const jobs = shallowRef<KnowledgeJob[]>([]);
const sources = shallowRef<KnowledgeSource[]>([]);
const sourcePage = shallowRef(1);
const sourcePageSize = shallowRef(10);
const sourceTotal = shallowRef(0);
const syncJob = shallowRef<WeiboSyncJob | null>(null);
const selectedDataset = shallowRef('');
const websiteUrl = shallowRef('');
const weiboId = shallowRef('');
const weiboText = shallowRef('');
const weiboUrl = shallowRef('');
const weiboPublishedAt = shallowRef('');
const loading = shallowRef(false);
const submitting = shallowRef(false);
let refreshTimer: ReturnType<typeof setInterval> | undefined;
let syncJobRestoreAttempted = false;

const activeJobs = computed(() => jobs.value.filter((job) => ['QUEUED', 'PROCESSING', 'INDEXING'].includes(job.status)).length);
const canImportKnowledge = computed(() => hasAccessByCodes(['knowledge:import']));
const canSyncWeibo = computed(() => hasAccessByCodes(['knowledge:sync']));

async function refresh() {
  loading.value = true;
  try {
    connection.value = await getKnowledgeConnectionApi();
    datasets.value = connection.value.configured ? await getKnowledgeDatasetsApi() : [];
    if (!datasets.value.some((dataset) => dataset.id === selectedDataset.value)) {
      selectedDataset.value = datasets.value[0]?.id ?? '';
    }
    jobs.value = await getKnowledgeJobsApi();
    if (selectedDataset.value) {
      await refreshSources(1);
    } else {
      sources.value = [];
      sourceTotal.value = 0;
    }
  } catch {
    message.error('读取知识库失败，请确认 knowledge-service、MySQL、RabbitMQ 和 Dify 配置。');
  } finally {
    loading.value = false;
  }
}

async function refreshSources(page = sourcePage.value, size = sourcePageSize.value) {
  if (!selectedDataset.value) return;
  const result = await getKnowledgeSourcesApi(selectedDataset.value, page, size);
  sources.value = result.items;
  sourcePage.value = result.page;
  sourcePageSize.value = result.size;
  sourceTotal.value = result.total;
}

function handleSourcePageChange(page: number, pageSize: number) {
  void refreshSources(page, pageSize).catch(() => message.error('读取已登记资料失败，请确认数据集和知识库权限。'));
}

function handleDatasetChange() {
  void refreshSources(1).catch(() => message.error('读取已登记资料失败，请确认数据集和知识库权限。'));
}

async function refreshSyncJob() {
  const job = syncJob.value;
  if (!job) {
    if (syncJobRestoreAttempted || !canSyncWeibo.value) return;
    syncJobRestoreAttempted = true;
    try {
      syncJob.value = await getLatestWeiboSyncJobApi();
    } catch {
      // A fresh installation may not have any sync job yet.
    }
    return;
  }
  if (['SUCCEEDED', 'FAILED'].includes(job.status)) return;
  try {
    syncJob.value = await getWeiboSyncJobApi(job.id);
  } catch {
    // Keep the last known progress visible; the next scheduled refresh will try again.
  }
}

async function handleUpload(file: File) {
  if (!selectedDataset.value) {
    message.warning('请先选择 Dify 数据集');
    return false;
  }
  submitting.value = true;
  try {
    const result = await uploadKnowledgeFileApi(selectedDataset.value, file);
    message.success(result.status === 'DUPLICATE' ? '这份资料已存在，已跳过重复导入' : '文件已进入异步索引队列');
    await refresh();
  } catch {
    message.error('文件导入失败，请查看后端任务日志');
  } finally {
    submitting.value = false;
  }
  return false;
}

async function importWebsite() {
  if (!selectedDataset.value || !websiteUrl.value.trim()) return;
  submitting.value = true;
  try {
    const result = await importKnowledgeWebsiteApi(selectedDataset.value, websiteUrl.value.trim());
    message.success(result.status === 'DUPLICATE' ? '该网页已经导入，已跳过' : '网页已进入清洗和索引队列');
    websiteUrl.value = '';
    await refresh();
  } catch {
    message.error('网页导入失败；仅允许公网 HTTP/HTTPS 地址，且目标站点需允许服务端访问');
  } finally {
    submitting.value = false;
  }
}

async function importWeiboPost() {
  if (!selectedDataset.value || !weiboId.value.trim() || !weiboText.value.trim() || !weiboPublishedAt.value) return;
  const publishedAt = new Date(weiboPublishedAt.value);
  if (Number.isNaN(publishedAt.getTime())) {
    message.warning('请填写有效的微博发布时间');
    return;
  }
  submitting.value = true;
  try {
    const result = await importWeiboPostApi({
      datasetId: selectedDataset.value,
      postId: weiboId.value.trim(),
      text: weiboText.value.trim(),
      url: weiboUrl.value.trim() || undefined,
      publishedAt: publishedAt.toISOString(),
    });
    message.success(result.status === 'DUPLICATE' ? '微博已存在，已去重' : '微博已加入知识索引队列');
    weiboId.value = '';
    weiboText.value = '';
    weiboUrl.value = '';
    weiboPublishedAt.value = '';
    await refresh();
  } catch {
    message.error('微博导入失败，请检查内容、数据集和后端配置');
  } finally {
    submitting.value = false;
  }
}

async function syncWeibo() {
  submitting.value = true;
  try {
    const result = await syncWeiboApi();
    syncJob.value = result;
    syncJobRestoreAttempted = true;
    message.success(result.status === 'SUCCEEDED' ? '该时间范围已同步完成' : '微博增量同步已加入后台队列');
  } catch {
    message.error('未能同步微博：请配置授权 API 地址、访问令牌和目标数据集');
  } finally {
    submitting.value = false;
  }
}

async function retryWeiboSync() {
  const job = syncJob.value;
  if (!job || job.status !== 'FAILED' || !canSyncWeibo.value) return;
  submitting.value = true;
  try {
    syncJob.value = await retryWeiboSyncApi(job.id);
    message.success(`微博同步已从第 ${job.currentPage + 1} 页继续`);
  } catch {
    message.error('微博同步任务未能重新排队，请刷新任务状态后重试');
  } finally {
    submitting.value = false;
  }
}

function statusColor(status: string) {
  if (status === 'SUCCEEDED') return 'text-green-600';
  if (status === 'FAILED') return 'text-red-600';
  if (status === 'DUPLICATE') return 'text-muted-foreground';
  return 'text-amber-600';
}

function sourceTypeLabel(sourceType: string) {
  const labels: Record<string, string> = {
    FILE: '文件',
    WEB: '网页',
    WEIBO: '微博正文',
    WEIBO_IMAGE: '微博图片附件',
  };
  return labels[sourceType] ?? sourceType;
}

function syncJobStatusLabel(status: WeiboSyncJob['status']) {
  if (status === 'QUEUED') return '排队中';
  if (status === 'PROCESSING') return '同步中';
  if (status === 'SUCCEEDED') return '已完成';
  return '失败';
}

onMounted(() => {
  void refresh();
  refreshTimer = setInterval(() => {
    void refresh();
    void refreshSyncJob();
  }, 5000);
});

onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer);
});
</script>

<template>
  <main class="space-y-5 p-5 text-foreground">
    <header class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <p class="text-sm text-primary">异步 RAG 数据管道</p>
      <h1 class="mt-1 text-2xl font-semibold">Dify 知识库与资料导入</h1>
      <p class="mt-2 max-w-5xl leading-7 text-muted-foreground">
        Vue 页面只发起导入并查询任务；knowledge-service 将任务写入 MySQL，再投递 RabbitMQ，消费者清洗来源并调用 Dify 建索引。Dify 负责文档解析、切片和向量化，服务端负责幂等、授权来源和保留策略。
      </p>
      <div v-if="syncJob" class="mt-4 rounded-lg border border-border bg-muted/20 p-4 text-sm">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <strong>微博月度同步：{{ syncJobStatusLabel(syncJob.status) }}</strong>
          <span class="text-muted-foreground">页 {{ syncJob.currentPage }} · 新增 {{ syncJob.acceptedCount }} 条 · 重复 {{ syncJob.duplicateCount }} 条</span>
          <Button v-if="canSyncWeibo && syncJob.status === 'FAILED'" size="small" :loading="submitting" @click="retryWeiboSync">从第 {{ syncJob.currentPage + 1 }} 页继续</Button>
        </div>
        <p class="mt-1 text-xs text-muted-foreground">同步范围 {{ syncJob.sinceAt }} 至 {{ syncJob.untilAt }}</p>
        <p v-if="syncJob.errorMessage" class="mt-2 text-red-600">{{ syncJob.errorMessage }}</p>
      </div>
    </header>

    <section class="grid gap-4 xl:grid-cols-3">
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground xl:col-span-1">
        <h2 class="font-semibold">连接状态</h2>
        <div v-if="connection" class="mt-4 space-y-3 text-sm">
          <p><span class="text-muted-foreground">服务端： </span>{{ connection.baseUrl }}</p>
          <p><span class="text-muted-foreground">Knowledge API Key： </span><span :class="connection.configured ? 'text-green-600' : 'text-amber-600'">{{ connection.configured ? '已配置' : '未配置' }}</span></p>
          <p><span class="text-muted-foreground">图片视觉描述： </span><span :class="connection.imageCaptionConfigured ? 'text-green-600' : 'text-amber-600'">{{ connection.imageCaptionConfigured ? '已配置' : '未配置' }}</span></p>
          <p><span class="text-muted-foreground">微博月度同步： </span><span :class="connection.weiboSyncConfigured ? 'text-green-600' : 'text-amber-600'">{{ connection.weiboSyncConfigured ? '已配置' : '未配置' }}</span></p>
          <p><span class="text-muted-foreground">待处理任务： </span>{{ activeJobs }}</p>
        </div>
        <Alert v-if="connection && !connection.configured" class="mt-4" type="warning" show-icon message="需要服务端 DIFY_KNOWLEDGE_API_KEY" description="在 IDEA Run Configuration 或 backend/.env 中配置。Compose 启动时使用 --env-file backend/.env；密钥不会由接口返回给浏览器。" />
        <Alert v-if="connection && !connection.imageCaptionConfigured" class="mt-4" type="info" show-icon message="纯图片内容检索需要图片视觉描述" description="在 knowledge-service 的 IDEA Run Configuration 或 backend/.env 中配置 DIFY_CHAT_API_KEY；没有文字的图片仍需要视觉模型才能建立可检索描述。" />
        <Alert v-if="connection && !connection.weiboSyncConfigured" class="mt-4" type="info" show-icon message="微博官方同步尚未配置" description="安装并完成微博官方 CLI 授权后，在 backend/.env 配置 WEIBO_CLI_TOKEN、WEIBO_DATASET_ID（需加入 DIFY_DATASET_IDS）；如接口要求用户 ID，再设置 WEIBO_TARGET_USER_ID。Token 只由 knowledge-service 子进程读取，不会发送到浏览器。" />
        <Button class="mt-4" :loading="loading" @click="refresh">刷新连接和任务</Button>
      </article>

      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground xl:col-span-2">
        <h2 class="font-semibold">选择目标知识库</h2>
        <Select v-model:value="selectedDataset" class="mt-3 w-full" :options="datasets.map((item) => ({ label: item.name, value: item.id }))" placeholder="先配置密钥并刷新数据集" @change="handleDatasetChange" />
        <p class="mt-2 break-all text-xs text-muted-foreground">数据集由服务端密钥访问。图片通过已发布的 Dify 视觉 Chatflow 提取可检索描述与文字，再写入知识库；Excel、PDF 等文档由 Dify 配置的解析器处理。</p>
        <div class="mt-4 flex flex-wrap items-center gap-3">
          <Upload v-if="canImportKnowledge" :show-upload-list="false" :before-upload="handleUpload" :disabled="!selectedDataset || submitting" accept=".pdf,.txt,.md,.doc,.docx,.xls,.xlsx,.csv,.html,.htm,.png,.jpg,.jpeg,.gif,.webp">
            <Button type="primary" :loading="submitting" :disabled="!selectedDataset">上传图片、Excel 或文档</Button>
          </Upload>
          <Alert v-else type="info" show-icon message="当前账号只有知识库查看权限" />
          <span class="text-xs text-muted-foreground">允许 PDF、Office、CSV、文本、HTML、PNG、JPG、GIF、WebP，图片最大 10 MB。</span>
        </div>
      </article>
    </section>

    <section class="grid gap-4 xl:grid-cols-2">
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">导入网页</h2>
        <p class="mt-1 text-sm leading-6 text-muted-foreground">服务端只抓取公网 HTTP/HTTPS 页面，不跟随重定向；脚本、导航、页脚等噪声会被移除后送入 Dify。</p>
        <div v-if="canImportKnowledge" class="mt-4 flex gap-2"><Input v-model:value="websiteUrl" placeholder="https://example.com/article" @press-enter="importWebsite" /><Button :loading="submitting" :disabled="!selectedDataset" @click="importWebsite">导入</Button></div>
        <Alert v-else class="mt-4" type="info" show-icon message="当前账号没有知识资料导入权限" />
      </article>
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">授权微博资料</h2>
        <p class="mt-1 text-sm leading-6 text-muted-foreground">可手动导入自己有权使用的微博正文，或配置授权 API 同步上一个完整自然月。手动与定时任务共用月份窗口并按微博 ID 去重；正文与图片附件会分别识别入库，按原发布时间满 90 天后从 Dify 和本地来源索引清理。</p>
        <div v-if="canImportKnowledge" class="mt-4 grid gap-2"><Input v-model:value="weiboId" placeholder="微博 postId（用于去重）" /><Input v-model:value="weiboUrl" placeholder="原文链接（可选）" /><Input v-model:value="weiboPublishedAt" type="datetime-local" aria-label="微博发布时间" /><Textarea v-model:value="weiboText" :rows="3" placeholder="微博正文" /><p class="text-xs text-muted-foreground">发布时间必填，用于自动同步月份归属和满 90 天后的清理。</p></div>
        <Alert v-else class="mt-4" type="info" show-icon message="当前账号没有知识资料导入权限" />
        <div v-if="canImportKnowledge || canSyncWeibo" class="mt-3 flex gap-2"><Button v-if="canImportKnowledge" :loading="submitting" :disabled="!selectedDataset || !weiboId.trim() || !weiboText.trim() || !weiboPublishedAt" @click="importWeiboPost">导入授权内容</Button><Button v-if="canSyncWeibo" :loading="submitting" :disabled="!connection?.weiboSyncConfigured" @click="syncWeibo">立即执行月度增量同步</Button></div>
      </article>
    </section>

    <section class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <div class="flex items-center justify-between gap-3"><h2 class="font-semibold">导入任务</h2><Button size="small" :loading="loading" @click="refresh">刷新</Button></div>
      <Table class="mt-3" :data-source="jobs" :pagination="{ pageSize: 8 }" row-key="id" size="small">
        <TableColumn title="来源类型" data-index="sourceType"><template #default="{ text }">{{ sourceTypeLabel(text) }}</template></TableColumn>
        <TableColumn title="来源名称" data-index="sourceName" />
        <TableColumn title="状态" data-index="status"><template #default="{ text }"><span :class="statusColor(text)">{{ text }}</span></template></TableColumn>
        <TableColumn title="最近更新" data-index="updatedAt" />
        <TableColumn title="错误信息" data-index="errorMessage" />
      </Table>
    </section>

    <section class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <div class="flex items-center justify-between gap-3"><div><h2 class="font-semibold">已登记资料</h2><p class="mt-1 text-xs text-muted-foreground">只显示当前选中数据集的来源元数据；正文与去重摘要保留在服务端。</p></div><Button size="small" :disabled="!selectedDataset" :loading="loading" @click="refreshSources()">刷新</Button></div>
      <Table class="mt-3" :data-source="sources" :pagination="false" row-key="id" size="small">
        <TableColumn title="类型" data-index="sourceType"><template #default="{ text }">{{ sourceTypeLabel(text) }}</template></TableColumn>
        <TableColumn title="来源名称" data-index="title" />
        <TableColumn title="状态" data-index="status"><template #default="{ text }"><span :class="statusColor(text)">{{ text }}</span></template></TableColumn>
        <TableColumn title="发布时间" data-index="publishedAt" />
        <TableColumn title="导入时间" data-index="importedAt" />
        <TableColumn title="过期时间" data-index="expiresAt" />
        <TableColumn title="原文链接" data-index="url"><template #default="{ text }"><a v-if="text" :href="text" target="_blank" rel="noreferrer" class="text-primary underline">打开</a><span v-else class="text-muted-foreground">—</span></template></TableColumn>
      </Table>
      <Pagination v-if="sourceTotal" class="mt-4 text-right" :current="sourcePage" :page-size="sourcePageSize" :total="sourceTotal" show-size-changer @change="handleSourcePageChange" />
      <p v-else class="mt-4 text-center text-sm text-muted-foreground">当前数据集尚无登记资料</p>
    </section>

    <details class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <summary class="cursor-pointer font-semibold">后端配置与真实代码路径</summary>
      <pre class="mt-3 overflow-auto rounded bg-muted p-4 text-xs">DIFY_BASE_URL=http://localhost/v1
DIFY_KNOWLEDGE_API_KEY=dataset-...
RABBITMQ_HOST=localhost
WEIBO_PROVIDER=official-cli
WEIBO_CLI_TOKEN=server-side-secret
WEIBO_CLI_GROUP=statuses
WEIBO_CLI_ACTION=user_timeline/biz
WEIBO_TARGET_USER_ID=
WEIBO_DATASET_ID=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx</pre>
      <p class="mt-2 text-sm leading-6 text-muted-foreground">默认使用官方 CLI 的 machine-readable JSON 输出，并按其账号实时命令参数组装分页请求；调用超时 35 秒，避免任务队列长期占用。帖子按原始发布时间过滤到上一个完整自然月，图片经公网地址校验并由 Dify 视觉 Chatflow 生成描述后入库，90 天后清理。不会爬取登录态网页或绕过平台限制。只有明确设置 WEIBO_PROVIDER=rest-adapter 时才会调用自建兼容 REST 适配器。</p>
      <details class="mt-3 rounded-lg border border-border p-3"><summary class="cursor-pointer text-sm font-medium">官方微博授权准备</summary><ol class="mt-3 list-decimal space-y-2 pl-5 text-sm leading-6 text-muted-foreground"><li>按<a href="https://open.weibo.com/cli/quickstart" target="_blank" rel="noreferrer" class="text-primary underline">微博官方手册</a>完成开发者认证，并开通体验服务或正式服务。</li><li>安装 <code>npm install -g @weibo-ai/weibo-cli@0.9.10</code>，运行 <code>weibo auth login --device</code> 和 <code>weibo doctor</code> 完成授权。</li><li>从 CLI 安全导出访问令牌并只写入 Git 忽略的 <code>backend/.env</code> 的 <code>WEIBO_CLI_TOKEN</code>；若使用短期令牌，优先配置 <code>WEIBO_CLI_REFRESH_TOKEN</code>。</li><li>默认命令为 <code>statuses user_timeline/biz</code>；若命令 schema 要求目标账号 ID，设置 <code>WEIBO_TARGET_USER_ID</code>。再将 <code>WEIBO_DATASET_ID</code> 加入 Dify 的服务端白名单。</li></ol></details>
      <ul class="mt-3 list-inside list-disc space-y-1 text-xs text-muted-foreground">
        <li>Controller：backend/knowledge-service/src/main/java/com/learning/cloud/controller/KnowledgeController.java</li>
        <li>导入与去重：backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeIngestionService.java</li>
        <li>月同步、90 天清理、索引状态轮询：backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeMaintenanceService.java</li>
        <li>RabbitMQ 重试/DLQ：backend/knowledge-service/src/main/java/com/learning/cloud/config/KnowledgeQueueConfig.java</li>
        <li>任务和来源表：backend/knowledge-service/src/main/resources/schema.sql</li>
      </ul>
    </details>
  </main>
</template>
