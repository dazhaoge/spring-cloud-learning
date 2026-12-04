<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import { message } from 'ant-design-vue';

import {
  createSeckillOrderApi,
  getSeckillActivityApi,
  getSeckillOrderApi,
  type SeckillOrderStatus,
} from '#/api/core/seckill';
import { getOperationLogsApi, type OperationLog } from '#/api/core/logs';

import {
  backendLessonGuides,
  backendLessons,
  type BackendLesson,
  type BackendLessonGuide,
} from './lessons';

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
const orderStatusText = computed(() => ({
  PENDING: '订单处理中，正在等待后端异步落库',
  SUCCEEDED: '下单成功，库存占用已确认',
  FAILED: '下单失败，系统正在回补预占库存',
}[order.value?.status ?? ''] ?? ''));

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

onMounted(() => {
  if (moduleId.value === 'seckill') void loadActivity();
  if (moduleId.value === 'logging') void loadLogs(1);
});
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
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <p class="text-sm text-primary">Spring Cloud 后端教程</p>
      <h1 class="mt-2 text-2xl font-semibold">{{ lesson.title }}</h1>
      <p class="mt-2 text-muted-foreground">{{ lesson.summary }}</p>
    </header>

    <section class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="font-semibold">学习步骤</h2>
      <ol class="mt-3 list-decimal space-y-2 pl-5 text-muted-foreground">
        <li v-for="step in lesson.steps" :key="step">{{ step }}</li>
      </ol>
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

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">跟着这些后端源码阅读</h2>
        <ol class="mt-3 list-decimal space-y-2 pl-5 font-mono text-sm text-muted-foreground">
          <li v-for="file in guide.files" :key="file" class="break-all">{{ file }}</li>
        </ol>
      </article>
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
