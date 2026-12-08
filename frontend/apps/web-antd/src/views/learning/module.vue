<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { message } from 'ant-design-vue';

import {
  createSeckillOrderApi,
  getSeckillActivityApi,
  getSeckillOrderApi,
} from '#/api/core/seckill';
import type { SeckillOrderStatus } from '#/api/core/seckill';
import { getOperationLogsApi } from '#/api/core/logs';
import type { OperationLog } from '#/api/core/logs';
import {
  getCacheDemoFormApi,
  getJvmMetricsApi,
  getWalletAccountsApi,
  getWalletProjectionApi,
  reindexFormsInEsApi,
  searchFormsInEsApi,
  transferWalletApi,
} from '#/api/core/backend-demos';
import type { CacheDemoForm, JvmMetrics, WalletAccount, WalletProjection, WalletTransfer } from '#/api/core/backend-demos';

import BackendSourceCode from './BackendSourceCode.vue';
import {
  backendLessonGuides,
  backendLessons,
} from './lessons';
import type { BackendLesson, BackendLessonGuide } from './lessons';

const route = useRoute();
const moduleId = computed(() => route.path.split('/').at(-1) ?? '');
const activityId = 1001;
const remainingStock = ref<number | null>(null);
const confirmedStock = ref<number | null>(null);
const submitting = ref(false);
const seckillMessage = ref('');
const order = ref<SeckillOrderStatus | null>(null);
const logRows = ref<OperationLog[]>([]);
const logPage = ref(1);
const logTotal = ref(0);
const logKeyword = ref('');
const loadingLogs = ref(false);
const walletAccounts = ref<WalletAccount[]>([]);
const walletFrom = ref('DEMO-1001');
const walletTo = ref('DEMO-1002');
const walletAmount = ref(10);
const walletBusy = ref(false);
const walletError = ref('');
const walletResult = ref<WalletTransfer | null>(null);
const walletProjection = ref<WalletProjection | null>(null);
const lastTransfer = ref<{ key: string; data: { fromAccount: string; toAccount: string; amount: number } } | null>(null);
const walletTotal = computed(() => walletAccounts.value.reduce((sum, account) => sum + account.balance, 0));
const cacheId = ref(1);
const cacheBusy = ref(false);
const cacheResult = ref<CacheDemoForm | null>(null);
const searchKeyword = ref('');
const searchBusy = ref(false);
const searchResult = ref('');
const searchError = ref('');
const reindexMessage = ref('');
const jvmMetrics = ref<JvmMetrics | null>(null);
const jvmBusy = ref(false);
const jvmError = ref('');
const orderStatusText = computed(() => {
  const status = order.value?.status;
  if (status === 'PENDING') return '订单处理中，正在等待后端异步落库';
  if (status === 'SUCCEEDED') return '下单成功，库存占用已确认';
  if (status === 'FAILED') return '下单失败，系统正在回补预占库存';
  return '';
});

async function loadWallet() {
  walletAccounts.value = await getWalletAccountsApi();
  if (!walletAccounts.value.some((account) => account.accountNo === walletFrom.value)) {
    walletFrom.value = walletAccounts.value[0]?.accountNo ?? '';
  }
  if (!walletAccounts.value.some((account) => account.accountNo === walletTo.value) || walletTo.value === walletFrom.value) {
    walletTo.value = walletAccounts.value.find((account) => account.accountNo !== walletFrom.value)?.accountNo ?? '';
  }
}

async function refreshWalletProjection(accountNo: string) {
  for (let attempt = 0; attempt < 10; attempt += 1) {
    walletProjection.value = await getWalletProjectionApi(accountNo);
    if (walletProjection.value.synchronizedView) return;
    await new Promise((resolve) => window.setTimeout(resolve, 300));
  }
}

async function submitTransfer(retry = false) {
  if (walletBusy.value) return;
  const data = retry ? lastTransfer.value?.data : {
    fromAccount: walletFrom.value,
    toAccount: walletTo.value,
    amount: Number(walletAmount.value),
  };
  if (!data) return;
  const key = retry ? lastTransfer.value?.key : globalThis.crypto.randomUUID();
  if (!key) return;
  walletBusy.value = true;
  walletError.value = '';
  try {
    if (!retry) lastTransfer.value = { key, data };
    walletResult.value = await transferWalletApi(key, data);
  } catch (error) {
    walletError.value = error instanceof Error ? error.message : '交易请求失败，请检查服务日志。';
    walletBusy.value = false;
    return;
  }
  try {
    await loadWallet();
    if (walletResult.value?.status === 'SUCCEEDED') await refreshWalletProjection(data.fromAccount);
  } catch {
    walletError.value = '交易接口已返回结果，但刷新账户/投影失败；请点“刷新主账”核对，不要据此重复转账。';
  } finally {
    walletBusy.value = false;
  }
}

async function loadCacheDemo() {
  cacheBusy.value = true;
  try { cacheResult.value = await getCacheDemoFormApi(Number(cacheId.value)); }
  catch (error) { message.error(error instanceof Error ? error.message : '缓存接口请求失败。'); }
  finally { cacheBusy.value = false; }
}

async function searchInElasticsearch() {
  searchBusy.value = true;
  searchError.value = '';
  try { searchResult.value = JSON.stringify(await searchFormsInEsApi(searchKeyword.value), null, 2); }
  catch (error) { searchError.value = error instanceof Error ? error.message : '搜索服务请求失败。'; }
  finally { searchBusy.value = false; }
}

async function reindexElasticsearch() {
  searchBusy.value = true;
  searchError.value = '';
  reindexMessage.value = '';
  try { reindexMessage.value = JSON.stringify(await reindexFormsInEsApi()); }
  catch (error) { searchError.value = error instanceof Error ? error.message : '重建索引失败。'; }
  finally { searchBusy.value = false; }
}

function formatBytes(bytes: number) {
  if (bytes < 1024) return `${bytes} B`;
  const units = ['KB', 'MB', 'GB', 'TB'];
  let value = bytes / 1024;
  let unitIndex = 0;
  while (value >= 1024 && unitIndex < units.length - 1) {
    value /= 1024;
    unitIndex += 1;
  }
  return `${value.toFixed(1)} ${units[unitIndex]}`;
}

function formatDuration(milliseconds: number) {
  const totalSeconds = Math.floor(milliseconds / 1000);
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  return `${hours} 小时 ${minutes} 分 ${seconds} 秒`;
}

async function loadJvmMetrics() {
  jvmBusy.value = true;
  jvmError.value = '';
  try {
    jvmMetrics.value = await getJvmMetricsApi();
  } catch (error) {
    jvmError.value = error instanceof Error ? error.message : 'JVM 指标读取失败，请确认 form-service 已在 IDEA 启动。';
  } finally {
    jvmBusy.value = false;
  }
}

async function loadActivity() {
  try {
    const result = await getSeckillActivityApi(activityId);
    remainingStock.value = result.remainingStock;
    confirmedStock.value = result.confirmedStock;
  } catch {
    seckillMessage.value = '读取活动库存失败，请确认后端服务与 Redis 已启动。';
  }
}

async function loadLogs(page = logPage.value) {
  loadingLogs.value = true;
  try {
    const result = await getOperationLogsApi(page, 10, logKeyword.value.trim());
    logRows.value = result.items;
    logPage.value = result.page;
    logTotal.value = result.total;
  } catch {
    message.error('读取审计日志失败，请使用管理员账号并确认后端服务已启动。');
  } finally {
    loadingLogs.value = false;
  }
}

async function startSeckill() {
  if (submitting.value) return;
  submitting.value = true;
  seckillMessage.value = '';
  order.value = null;
  try {
    const result = await createSeckillOrderApi(activityId);
    seckillMessage.value = result.message;
    if (!result.accepted || result.orderId === null) {
      await loadActivity();
      return;
    }
    const orderId = result.orderId;
    for (let attempt = 0; attempt < 20; attempt += 1) {
      order.value = await getSeckillOrderApi(orderId);
      if (order.value.status !== 'PENDING') break;
      await new Promise((resolve) => window.setTimeout(resolve, 500));
    }
    await loadActivity();
    if (order.value?.status === 'FAILED') {
      message.error('订单处理失败，预占库存已进入补偿流程。');
    }
  } catch {
    seckillMessage.value = '请求失败，请查看后端日志。';
  } finally {
    submitting.value = false;
  }
}

function initializeLesson(id: string) {
  if (id === 'jvm') void loadJvmMetrics();
  if (id === 'seckill') void loadActivity();
  if (id === 'logging') void loadLogs(1);
  if (id === 'transactions') void loadWallet().catch(() => { walletError.value = '读取演示账户失败，请先执行 wallet_* 数据表脚本。'; });
}
onMounted(() => initializeLesson(moduleId.value));
watch(moduleId, initializeLesson);
const missingLesson: BackendLesson = {
  title: '未找到此课程',
  summary: '请从左侧后端学习路线菜单选择一个模块。',
  steps: [],
  configTitle: '后端配置示例',
  config: '',
  codeTitle: 'Java 示例',
  code: '',
  notes: [],
};
const emptyGuide: BackendLessonGuide = {
  files: [],
  verify: [],
  pitfalls: [],
  exercises: [],
};
const lesson = computed(() => {
  return backendLessons[moduleId.value] ?? missingLesson;
});
const guide = computed(() => backendLessonGuides[moduleId.value] ?? emptyGuide);

async function copyInterviewSummary() {
  const answer = lesson.value.interviewSummary;
  if (!answer) return;
  try {
    await navigator.clipboard.writeText(answer);
    message.success('面试串讲稿已复制');
  } catch {
    message.error('复制失败，请手动选择文本复制');
  }
}
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <p class="text-sm text-primary">Spring Cloud 后端教程</p>
      <h1 class="mt-2 text-2xl font-semibold">{{ lesson.title }}</h1>
      <p class="mt-2 text-muted-foreground">{{ lesson.summary }}</p>
    </header>

    <section v-if="moduleId === 'jvm'" class="space-y-4 rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 class="text-lg font-semibold">当前 form-service JVM 快照</h2>
          <p class="mt-1 text-sm text-muted-foreground">只读取当前运行进程的 MXBean 指标，不会主动触发 GC。</p>
        </div>
        <button type="button" class="rounded-md bg-primary px-4 py-2 text-sm text-primary-foreground disabled:opacity-50" :disabled="jvmBusy" @click="loadJvmMetrics">
          {{ jvmBusy ? '读取中…' : '刷新指标' }}
        </button>
      </div>
      <p v-if="jvmError" class="rounded-md bg-destructive/10 p-3 text-sm text-destructive">{{ jvmError }}</p>
      <template v-if="jvmMetrics">
        <div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <article class="rounded-md border border-border p-4">
            <p class="text-sm text-muted-foreground">堆已使用 / 最大</p>
            <p class="mt-2 text-xl font-semibold">{{ formatBytes(jvmMetrics.heapUsedBytes) }} / {{ formatBytes(jvmMetrics.heapMaxBytes) }}</p>
            <p class="mt-1 text-sm text-muted-foreground">{{ jvmMetrics.heapUsagePercent === null ? '最大堆未设置' : `${jvmMetrics.heapUsagePercent.toFixed(1)}%` }}</p>
          </article>
          <article class="rounded-md border border-border p-4">
            <p class="text-sm text-muted-foreground">堆已提交</p>
            <p class="mt-2 text-xl font-semibold">{{ formatBytes(jvmMetrics.heapCommittedBytes) }}</p>
            <p class="mt-1 text-sm text-muted-foreground">JVM 已向操作系统申请的堆容量</p>
          </article>
          <article class="rounded-md border border-border p-4">
            <p class="text-sm text-muted-foreground">非堆已使用</p>
            <p class="mt-2 text-xl font-semibold">{{ formatBytes(jvmMetrics.nonHeapUsedBytes) }}</p>
            <p class="mt-1 text-sm text-muted-foreground">包含类元数据等区域</p>
          </article>
          <article class="rounded-md border border-border p-4">
            <p class="text-sm text-muted-foreground">进程运行时间</p>
            <p class="mt-2 text-xl font-semibold">{{ formatDuration(jvmMetrics.uptimeMs) }}</p>
            <p class="mt-1 text-sm text-muted-foreground">{{ jvmMetrics.availableProcessors }} 个可用处理器</p>
          </article>
        </div>
        <div>
          <h3 class="font-semibold">GC 收集器累计值</h3>
          <p class="mt-1 text-sm text-muted-foreground">次数与耗时自进程启动累计；需要识别 Full GC 时请结合下方统一 GC 日志。</p>
          <div class="mt-3 overflow-x-auto rounded-md border border-border">
            <table class="w-full min-w-[520px] text-left text-sm">
              <thead class="bg-muted text-muted-foreground"><tr><th class="p-3">收集器</th><th class="p-3">累计次数</th><th class="p-3">累计耗时</th></tr></thead>
              <tbody>
                <tr v-for="collector in jvmMetrics.collectors" :key="collector.name" class="border-t border-border">
                  <td class="p-3">{{ collector.name }}</td>
                  <td class="p-3">{{ collector.collectionCount < 0 ? '不可用' : collector.collectionCount }}</td>
                  <td class="p-3">{{ collector.collectionTimeMs < 0 ? '不可用' : `${collector.collectionTimeMs} ms` }}</td>
                </tr>
                <tr v-if="jvmMetrics.collectors.length === 0" class="border-t border-border"><td colspan="3" class="p-3 text-muted-foreground">当前 JVM 未报告 GC 收集器。</td></tr>
              </tbody>
            </table>
          </div>
          <p class="mt-3 text-xs text-muted-foreground">{{ jvmMetrics.vmName }} · Java {{ jvmMetrics.javaVersion }}</p>
        </div>
      </template>
    </section>

    <section class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="font-semibold">学习步骤</h2>
      <ol class="mt-3 list-decimal space-y-2 pl-5 text-muted-foreground">
        <li v-for="step in lesson.steps" :key="step">{{ step }}</li>
      </ol>
    </section>

    <section v-if="lesson.interviewQuestions?.length" class="space-y-3 rounded-lg border border-border bg-card p-5 text-card-foreground">
      <div class="mb-4">
        <h2 class="text-lg font-semibold">{{ lesson.title }}：面试八股问答</h2>
        <p class="mt-1 text-sm text-muted-foreground">共 {{ lesson.interviewQuestions.length }} 题。点开问题查看可直接组织成面试回答的原理、边界和实践要点。</p>
      </div>
      <details v-for="item in lesson.interviewQuestions" :key="item.question" class="group rounded-md border border-border open:border-primary/40">
        <summary class="cursor-pointer list-none px-4 py-3 font-medium marker:hidden">
          <span class="flex items-center justify-between gap-3">{{ item.question }}<span class="shrink-0 text-muted-foreground transition-transform group-open:rotate-180">⌄</span></span>
        </summary>
        <p class="border-t border-border px-4 py-4 text-sm leading-7 text-muted-foreground">{{ item.answer }}</p>
      </details>
    </section>

    <section v-if="lesson.interviewSummary" class="rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 class="text-lg font-semibold">面试串讲稿</h2>
          <p class="mt-1 text-sm text-muted-foreground">按“问题拆解 → 原理 → 方案取舍 → 生产验证”组织，可直接练习口述。</p>
        </div>
        <button type="button" class="rounded-md border border-border px-3 py-2 text-sm hover:bg-muted" @click="copyInterviewSummary">复制回答</button>
      </div>
      <p class="mt-4 whitespace-pre-line text-sm leading-7 text-foreground">{{ lesson.interviewSummary }}</p>
    </section>

    <section v-if="['transactions', 'cache-defense', 'elasticsearch'].includes(moduleId)" class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="font-semibold">后端处理流程图</h2>
      <div v-if="moduleId === 'transactions'" class="mt-4 grid gap-3 text-center text-sm md:grid-cols-5">
        <div class="rounded-md border border-border bg-muted p-3">HTTP 请求<br />Idempotency-Key</div><div class="rounded-md border border-border p-3">锁账户<br />条件扣款</div><div class="rounded-md border border-primary/40 bg-primary/5 p-3">MySQL 本地事务<br />余额 + 分录 + Outbox</div><div class="rounded-md border border-border p-3">Relay + Confirm<br />RabbitMQ</div><div class="rounded-md border border-border p-3">eventId 去重<br />version 更新投影</div>
      </div>
      <div v-else-if="moduleId === 'cache-defense'" class="mt-4 grid gap-3 text-center text-sm md:grid-cols-4">
        <div class="rounded-md border border-border p-3">请求 ID<br />参数校验</div><div class="rounded-md border border-border p-3">Redis 命中？<br />返回缓存</div><div class="rounded-md border border-border p-3">SET NX 锁<br />再次检查缓存</div><div class="rounded-md border border-primary/40 bg-primary/5 p-3">MySQL 回源<br />空值 TTL / 随机 TTL</div>
      </div>
      <div v-else class="mt-4 grid gap-3 text-center text-sm md:grid-cols-4">
        <div class="rounded-md border border-border p-3">MySQL<br />业务源数据</div><div class="rounded-md border border-border p-3">批量同步<br />Bulk NDJSON</div><div class="rounded-md border border-primary/40 bg-primary/5 p-3">Elasticsearch<br />mapping + inverted index</div><div class="rounded-md border border-border p-3">multi_match<br />分页 / 排序</div>
      </div>
      <p class="mt-3 text-xs text-muted-foreground">箭头表示处理顺序；余额主账以 MySQL 为准，异步投影与 ES 都是可重建读模型。</p>
    </section>

    <section v-if="moduleId === 'logging'" class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 class="text-lg font-semibold">秒杀业务审计日志</h2>
          <p class="mt-1 text-sm text-muted-foreground">记录参与、异步下单和库存补偿结果；访问接口要求 user:list 管理权限。</p>
        </div>
        <div class="flex gap-2">
          <input v-model="logKeyword" class="rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground" placeholder="搜索用户、操作或结果" @keyup.enter="loadLogs(1)" />
          <button type="button" class="rounded-md border border-border px-3 py-2 text-sm" :disabled="loadingLogs" @click="loadLogs(1)">查询</button>
        </div>
      </div>
      <div class="mt-4 overflow-x-auto">
        <table class="w-full min-w-[720px] text-left text-sm">
          <thead class="border-b border-border text-muted-foreground"><tr><th class="p-3">时间</th><th class="p-3">用户</th><th class="p-3">操作</th><th class="p-3">详情</th><th class="p-3">结果</th></tr></thead>
          <tbody>
            <tr v-for="row in logRows" :key="row.id" class="border-b border-border/70">
              <td class="p-3">{{ row.createdAt }}</td><td class="p-3">{{ row.username }}</td><td class="p-3">{{ row.action }}</td><td class="p-3">{{ row.detail }}</td><td class="p-3">{{ row.result }}</td>
            </tr>
            <tr v-if="!loadingLogs && logRows.length === 0"><td colspan="5" class="p-6 text-center text-muted-foreground">暂无日志；先在秒杀教程页完成一次操作。</td></tr>
          </tbody>
        </table>
      </div>
      <div class="mt-4 flex items-center justify-between text-sm text-muted-foreground">
        <span>共 {{ logTotal }} 条，第 {{ logPage }} 页</span>
        <div class="flex gap-2"><button class="rounded border border-border px-3 py-1 disabled:opacity-40" :disabled="logPage <= 1 || loadingLogs" @click="loadLogs(logPage - 1)">上一页</button><button class="rounded border border-border px-3 py-1 disabled:opacity-40" :disabled="logPage * 10 >= logTotal || loadingLogs" @click="loadLogs(logPage + 1)">下一页</button></div>
      </div>
    </section>

    <section v-if="moduleId === 'seckill'" class="rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <div class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 class="text-lg font-semibold">可交互秒杀：学习活动 #{{ activityId }}</h2>
          <p class="mt-1 text-sm text-muted-foreground">真实调用后端接口，经 Redis Lua 预占、RabbitMQ 异步处理订单。</p>
        </div>
        <div class="flex gap-6 text-right">
          <div><p class="text-sm text-muted-foreground">可用库存（含预占）</p><p class="text-3xl font-bold tabular-nums">{{ remainingStock ?? '—' }}</p></div>
          <div><p class="text-sm text-muted-foreground">MySQL 已确认成交后剩余</p><p class="text-3xl font-bold tabular-nums">{{ confirmedStock ?? '—' }}</p></div>
        </div>
      </div>
      <div class="mt-4 flex flex-wrap items-center gap-3">
        <button type="button" class="rounded-md bg-primary px-5 py-2 font-medium text-primary-foreground disabled:cursor-not-allowed disabled:opacity-50" :disabled="submitting || remainingStock === 0" @click="startSeckill">
          {{ submitting ? '提交中…' : remainingStock === 0 ? '已售罄' : '立即秒杀' }}
        </button>
        <button type="button" class="rounded-md border border-border px-4 py-2" :disabled="submitting" @click="loadActivity">刷新库存</button>
        <span class="text-sm text-muted-foreground">{{ seckillMessage }}</span>
      </div>
      <p v-if="order" class="mt-4 rounded-md bg-muted p-3 text-sm">
        订单 #{{ order.orderId }}：{{ orderStatusText }}（{{ order.status }}）
      </p>
      <p class="mt-3 text-xs text-muted-foreground">需要先登录。Redis 只预占防止并发超卖；RabbitMQ 消费成功后，MySQL 在同一事务内扣减最终库存并确认订单。失败则释放预占。</p>
    </section>

    <section v-if="moduleId === 'transactions'" class="space-y-4 rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div><h2 class="text-lg font-semibold">交互转账：MySQL 主账 + RabbitMQ 投影</h2><p class="mt-1 text-sm text-muted-foreground">账户余额合计：{{ walletTotal.toFixed(2) }}。转账失败时整笔 SQL 事务回滚。</p></div>
        <button type="button" class="rounded-md border border-border px-3 py-2 text-sm" :disabled="walletBusy" @click="loadWallet">刷新主账</button>
      </div>
      <p v-if="walletError" class="rounded-md bg-destructive/10 p-3 text-sm text-destructive">{{ walletError }}</p>
      <div class="grid gap-3 md:grid-cols-2">
        <article v-for="account in walletAccounts" :key="account.accountNo" class="rounded-md border border-border p-4">
          <div class="flex justify-between gap-3"><span>{{ account.displayName }} · {{ account.accountNo }}</span><strong>{{ account.balance.toFixed(2) }}</strong></div>
          <p class="mt-1 text-xs text-muted-foreground">主账版本 {{ account.version }}</p>
        </article>
      </div>
      <div class="grid gap-3 md:grid-cols-4">
        <label class="text-sm">转出账户<select v-model="walletFrom" class="mt-1 w-full rounded-md border border-border bg-background px-3 py-2"><option v-for="account in walletAccounts" :key="account.accountNo" :value="account.accountNo">{{ account.accountNo }}</option></select></label>
        <label class="text-sm">转入账户<select v-model="walletTo" class="mt-1 w-full rounded-md border border-border bg-background px-3 py-2"><option v-for="account in walletAccounts" :key="account.accountNo" :value="account.accountNo">{{ account.accountNo }}</option></select></label>
        <label class="text-sm">金额<input v-model.number="walletAmount" type="number" min="0.01" step="0.01" class="mt-1 w-full rounded-md border border-border bg-background px-3 py-2" /></label>
        <div class="flex items-end gap-2"><button type="button" class="rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="walletBusy || walletAccounts.length < 2" @click="submitTransfer()">{{ walletBusy ? '处理中…' : '提交转账' }}</button><button type="button" class="rounded-md border border-border px-3 py-2 text-sm disabled:opacity-50" :disabled="walletBusy || !lastTransfer" @click="submitTransfer(true)">重复发送同一请求</button></div>
      </div>
      <p v-if="walletResult" class="rounded-md bg-muted p-3 text-sm">交易 #{{ walletResult.transferId }}：{{ walletResult.status }} · {{ walletResult.message }} · {{ walletResult.duplicateRequest ? '幂等结果' : '新请求' }}</p>
      <p v-if="walletProjection" class="text-sm text-muted-foreground">{{ walletProjection.accountNo }} 异步余额投影：{{ walletProjection.balance ?? '等待首次同步' }}；{{ walletProjection.synchronizedView ? '已与主账版本同步' : '正在同步，资金主账以账户列表为准' }}</p>
    </section>

    <section v-if="moduleId === 'cache-defense'" class="rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <h2 class="text-lg font-semibold">交互缓存查询</h2><p class="mt-1 text-sm text-muted-foreground">反复查询同一个 demo_form ID，观察缓存命中；正数但不存在的 ID 会走短 TTL 空值缓存。</p>
      <div class="mt-4 flex flex-wrap gap-2"><input v-model.number="cacheId" type="number" min="1" class="rounded-md border border-border bg-background px-3 py-2" placeholder="表单 ID" /><button type="button" class="rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="cacheBusy" @click="loadCacheDemo">{{ cacheBusy ? '查询中…' : '查询缓存示例' }}</button></div>
      <pre v-if="cacheResult" class="mt-4 overflow-auto rounded-md bg-muted p-3 text-sm">{{ JSON.stringify(cacheResult, null, 2) }}</pre>
    </section>

    <section v-if="moduleId === 'elasticsearch'" class="rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <h2 class="text-lg font-semibold">交互搜索：MySQL → Elasticsearch</h2><p class="mt-1 text-sm text-muted-foreground">需要先在后端环境变量 backend/.env 设置 ELASTICSEARCH_ENABLED=true，并启动 Compose 的 search profile。</p>
      <div class="mt-4 flex flex-wrap gap-2"><input v-model="searchKeyword" class="min-w-64 rounded-md border border-border bg-background px-3 py-2" placeholder="搜索表单名称或描述" @keyup.enter="searchInElasticsearch" /><button type="button" class="rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="searchBusy" @click="searchInElasticsearch">搜索</button><button type="button" class="rounded-md border border-border px-4 py-2 disabled:opacity-50" :disabled="searchBusy" @click="reindexElasticsearch">从 MySQL 重建索引</button></div>
      <p v-if="searchError" class="mt-3 text-sm text-destructive">{{ searchError }}</p><p v-if="reindexMessage" class="mt-3 text-sm text-muted-foreground">索引结果：{{ reindexMessage }}</p><pre v-if="searchResult" class="mt-4 max-h-96 overflow-auto rounded-md bg-muted p-3 text-sm">{{ searchResult }}</pre>
    </section>

    <section class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="mb-1 font-semibold">跟着这些后端源码阅读</h2>
      <BackendSourceCode :files="guide.files" />
    </section>

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">一步一步验证</h2>
        <ol class="mt-3 list-decimal space-y-2 pl-5 text-sm text-muted-foreground">
          <li v-for="item in guide.verify" :key="item">{{ item }}</li>
        </ol>
      </article>
      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">初学者常见问题</h2>
        <ul class="mt-3 list-disc space-y-2 pl-5 text-sm text-muted-foreground">
          <li v-for="item in guide.pitfalls" :key="item">{{ item }}</li>
        </ul>
      </article>
      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">动手练习</h2>
        <ol class="mt-3 list-decimal space-y-2 pl-5 text-sm text-muted-foreground">
          <li v-for="item in guide.exercises" :key="item">{{ item }}</li>
        </ol>
      </article>
    </section>

    <section v-if="lesson.showRbacFlow" class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="mb-4 font-semibold">RBAC 授权流程图</h2>
      <div class="overflow-x-auto">
        <svg class="min-w-[900px]" viewBox="0 0 1100 470" role="img" aria-label="用户登录后由 JWT 过滤器加载数据库角色权限，后端校验接口权限，同时返回菜单和权限码控制前端显示">
          <defs>
            <marker id="rbac-arrow" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
              <path d="M0,0 L0,6 L9,3 z" fill="hsl(var(--muted-foreground))" />
            </marker>
          </defs>
          <g fill="hsl(var(--card))" stroke="hsl(var(--border))" stroke-width="2">
            <rect x="20" y="32" width="160" height="76" rx="12" />
            <rect x="220" y="32" width="160" height="76" rx="12" />
            <rect x="420" y="32" width="190" height="76" rx="12" />
            <rect x="650" y="32" width="190" height="76" rx="12" />
            <rect x="880" y="32" width="195" height="76" rx="12" />
            <rect x="70" y="350" width="220" height="76" rx="12" />
            <rect x="440" y="350" width="220" height="76" rx="12" />
            <rect x="810" y="350" width="220" height="76" rx="12" />
          </g>
          <g fill="none" stroke="hsl(var(--muted-foreground))" stroke-width="2" marker-end="url(#rbac-arrow)">
            <path d="M180 70 H215" /><path d="M380 70 H415" /><path d="M610 70 H645" /><path d="M840 70 H875" />
            <path d="M745 110 V210 H180 V345" /><path d="M745 210 H550 V345" /><path d="M550 210 H920 V345" />
          </g>
          <g fill="hsl(var(--foreground))" font-size="16" font-weight="600" text-anchor="middle">
            <text x="100" y="64"><tspan x="100">登录用户</tspan><tspan x="100" dy="24">POST /login</tspan></text>
            <text x="300" y="64"><tspan x="300">签名 JWT</tspan><tspan x="300" dy="24">Bearer Token</tspan></text>
            <text x="515" y="64"><tspan x="515">JwtAuthFilter</tspan><tspan x="515" dy="24">验签、识别用户</tspan></text>
            <text x="745" y="64"><tspan x="745">MySQL RBAC</tspan><tspan x="745" dy="24">用户 → 角色 → 权限</tspan></text>
            <text x="977" y="64"><tspan x="977">SecurityContext</tspan><tspan x="977" dy="24">当前请求权限集</tspan></text>
            <text x="180" y="382"><tspan x="180">@PreAuthorize</tspan><tspan x="180" dy="24">后端强制授权</tspan></text>
            <text x="550" y="382"><tspan x="550">/api/menu/all</tspan><tspan x="550" dy="24">后端过滤左侧菜单</tspan></text>
            <text x="920" y="382"><tspan x="920">/api/auth/codes</tspan><tspan x="920" dy="24">v-access 控制按钮</tspan></text>
          </g>
          <g fill="hsl(var(--muted-foreground))" font-size="13" text-anchor="middle">
            <text x="550" y="235">认证成功后，权限由数据库关系表计算</text>
            <text x="180" y="455">拒绝无权 API 请求并返回 403</text>
            <text x="550" y="455">只返回用户可访问的路由</text>
            <text x="920" y="455">仅影响显示，不能代替后端校验</text>
          </g>
        </svg>
      </div>
    </section>

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.configTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.config }}</code></pre>
      </article>
      <article class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.codeTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.code }}</code></pre>
      </article>
    </section>

    <section v-if="lesson.extraCode" class="grid gap-5 xl:grid-cols-2">
      <article class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.extraTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.extraCode }}</code></pre>
      </article>
      <article v-if="lesson.frontendCode" class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.frontendTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.frontendCode }}</code></pre>
      </article>
    </section>

    <aside class="rounded-lg border border-amber-500/30 bg-amber-500/5 p-5 text-foreground">
      <h2 class="font-semibold">概念补充</h2>
      <ul class="mt-3 list-disc space-y-2 pl-5 text-muted-foreground">
        <li v-for="note in lesson.notes" :key="note">{{ note }}</li>
      </ul>
    </aside>
  </main>
</template>
