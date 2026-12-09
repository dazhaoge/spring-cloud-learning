<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { message } from 'ant-design-vue';

import { getOperationLogsApi } from '#/api/core/logs';
import type { OperationLog } from '#/api/core/logs';
import {
  getCacheDemoFormApi,
  getJvmMetricsApi,
  reindexFormsInEsApi,
  searchFormsInEsApi,
} from '#/api/core/backend-demos';
import type { CacheDemoForm, JvmMetrics } from '#/api/core/backend-demos';
import {
  addCartItemApi,
  cancelCommerceOrderApi,
  confirmCartApi,
  getCartApi,
  getCommerceLedgerApi,
  getCommerceOrdersApi,
  getCommerceWalletApi,
  getManageableProductsApi,
  getStoreProductsApi,
  getStoreInventoryApi,
  payCommerceOrderApi,
  publishProductApi,
  removeCartItemApi,
  unpublishProductApi,
  updateCartQuantityApi,
} from '#/api/core/commerce';
import type { CartLine, CommerceOrder, CommercePayment, DemoWallet, PaymentLedgerEntry, StoreProduct } from '#/api/core/commerce';

import BackendSourceCode from './BackendSourceCode.vue';
import {
  backendLessonGuides,
  backendLessons,
} from './lessons';
import type { BackendLesson, BackendLessonGuide } from './lessons';

const route = useRoute();
const moduleId = computed(() => route.path.split('/').at(-1) ?? '');
const logRows = ref<OperationLog[]>([]);
const logPage = ref(1);
const logTotal = ref(0);
const logKeyword = ref('');
const loadingLogs = ref(false);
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
const storeProducts = ref<StoreProduct[]>([]);
const productStocks = ref<{ productId: number; total: number; available: number; reserved: number; sold: number; version: number }[]>([]);
const canManageProducts = ref(false);
const storeCart = ref<CartLine[]>([]);
const commerceOrders = ref<CommerceOrder[]>([]);
const commerceWallet = ref<DemoWallet | null>(null);
const commerceLedger = ref<PaymentLedgerEntry[]>([]);
const commerceBusy = ref(false);
const hasActiveCheckout = computed(() => commerceOrders.value.some((order) =>
  ['PENDING_INVENTORY', 'PENDING_PAYMENT', 'PAYMENT_PROCESSING'].includes(order.status),
));
const commerceError = ref('');
const checkoutKey = ref<string | null>(null);
const paymentKeys = ref(new Map<string, string>());
const commerceMessage = ref('');
const lastCommercePayment = ref<CommercePayment | null>(null);
const cartTotal = computed(() => {
  let total = 0;
  for (const line of storeCart.value) {
    const product = storeProducts.value.find((item) => item.id === line.productId);
    if (product) total += product.price * line.quantity;
  }
  return total;
});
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

async function refreshCommerce() {
  commerceBusy.value = true;
  commerceError.value = '';
  try {
    const [products, cart, orders, wallet, ledger, stocks] = await Promise.all([
      getStoreProductsApi(), getCartApi(), getCommerceOrdersApi(), getCommerceWalletApi(), getCommerceLedgerApi(), getStoreInventoryApi(),
    ]);
    storeProducts.value = products;
    productStocks.value = stocks;
    try {
      storeProducts.value = await getManageableProductsApi();
      canManageProducts.value = true;
    } catch {
      canManageProducts.value = false;
    }
    storeCart.value = cart;
    commerceOrders.value = orders;
    commerceWallet.value = wallet;
    commerceLedger.value = ledger;
  } catch (error) {
    commerceError.value = error instanceof Error ? error.message : '电商示例读取失败，请确认 IDEA 中商品、库存、购物车、订单、支付服务均已启动。';
  } finally {
    commerceBusy.value = false;
  }
}

async function addToCart(product: StoreProduct) {
  commerceBusy.value = true;
  commerceError.value = '';
  try {
    storeCart.value = await addCartItemApi(product.id, 1);
    checkoutKey.value = null;
    commerceMessage.value = `${product.name} 已加入购物车。订单服务会在确认下单时重新校验价格与上下架状态。`;
  } catch (error) {
    commerceError.value = error instanceof Error ? error.message : '加入购物车失败';
  } finally {
    commerceBusy.value = false;
  }
}

async function setCartQuantity(line: CartLine, quantity: number) {
  commerceBusy.value = true;
  try {
    storeCart.value = quantity <= 0
      ? await removeCartItemApi(line.productId)
      : await updateCartQuantityApi(line.productId, quantity);
    checkoutKey.value = null;
  } catch (error) {
    commerceError.value = error instanceof Error ? error.message : '更新购物车失败';
  } finally {
    commerceBusy.value = false;
  }
}

async function confirmCommerceOrder() {
  if (commerceBusy.value || storeCart.value.length === 0) return;
  commerceBusy.value = true;
  commerceError.value = '';
  commerceMessage.value = '';
  try {
    checkoutKey.value ??= globalThis.crypto.randomUUID();
    const created = await confirmCartApi(checkoutKey.value);
    checkoutKey.value = null;
    commerceMessage.value = `订单 ${created.orderNo} 已创建。库存通过 Outbox + RabbitMQ 异步预留，库存确认后进入待支付。`;
    await refreshCommerce();
  } catch (error) {
    commerceError.value = error instanceof Error ? `${error.message}；重试会复用同一个幂等键。` : '确认订单失败；重试会复用同一个幂等键。';
  } finally {
    commerceBusy.value = false;
  }
}

async function payCommerceOrder(order: CommerceOrder) {
  if (commerceBusy.value) return;
  commerceBusy.value = true;
  commerceError.value = '';
  lastCommercePayment.value = null;
  try {
    let key = paymentKeys.value.get(order.orderNo);
    if (!key) {
      key = globalThis.crypto.randomUUID();
      paymentKeys.value.set(order.orderNo, key);
    }
    lastCommercePayment.value = await payCommerceOrderApi(order.orderNo, key);
    // 请求已被订单 Outbox 接收，正常响应后下一次支付尝试应使用新 key；网络异常才保留原 key 重试。
    paymentKeys.value.delete(order.orderNo);
    commerceMessage.value = `${lastCommercePayment.value.message}（${lastCommercePayment.value.paymentNo}）`;
    await refreshCommerce();
  } catch (error) {
    commerceError.value = error instanceof Error ? `${error.message}；重试会复用同一个幂等键。` : '支付请求失败；重试会复用同一个幂等键。';
  } finally {
    commerceBusy.value = false;
  }
  if (lastCommercePayment.value?.status === 'PROCESSING') {
    void pollCommercePayment(order.orderNo);
  }
}

async function pollCommercePayment(orderNo: string) {
  for (let attempt = 0; attempt < 12; attempt += 1) {
    await new Promise((resolve) => setTimeout(resolve, 1000));
    try {
      const [orders, wallet, ledger, stocks] = await Promise.all([
        getCommerceOrdersApi(), getCommerceWalletApi(), getCommerceLedgerApi(), getStoreInventoryApi(),
      ]);
      commerceOrders.value = orders;
      commerceWallet.value = wallet;
      commerceLedger.value = ledger;
      productStocks.value = stocks;
      const settledOrder = orders.find((item) => item.orderNo === orderNo);
      if (settledOrder && settledOrder.status !== 'PAYMENT_PROCESSING') {
        if (settledOrder.status === 'PAID') commerceMessage.value = `订单 ${orderNo} 已支付，余额与复式账本已刷新。`;
        else if (settledOrder.status === 'PENDING_PAYMENT') commerceMessage.value = `订单 ${orderNo} 支付未成功，可在截止时间前重新支付。`;
        else commerceMessage.value = `订单 ${orderNo} 当前状态：${settledOrder.status}。`;
        return;
      }
    } catch {
      // Keep the durable payment request accepted; the user can refresh manually if polling is interrupted.
      return;
    }
  }
  commerceMessage.value = `订单 ${orderNo} 仍在处理中。支付请求已持久化，可以稍后手动刷新订单与账本。`;
}

async function cancelOrder(order: CommerceOrder) {
  commerceBusy.value = true;
  commerceError.value = '';
  try {
    await cancelCommerceOrderApi(order.orderNo);
    commerceMessage.value = '取消请求成功。订单服务使用状态 CAS，并通过 Outbox 通知库存服务释放预占。';
    await refreshCommerce();
  } catch (error) {
    commerceError.value = error instanceof Error ? error.message : '取消订单失败';
  } finally {
    commerceBusy.value = false;
  }
}

async function toggleProduct(product: StoreProduct) {
  commerceBusy.value = true;
  commerceError.value = '';
  try {
    await (product.status === 'ACTIVE'
      ? unpublishProductApi(product.id)
      : publishProductApi(product.id));
    commerceMessage.value = product.status === 'ACTIVE' ? '商品已下架。' : '商品已上架。';
    storeProducts.value = canManageProducts.value
      ? await getManageableProductsApi()
      : await getStoreProductsApi();
  } catch (error) {
    commerceError.value = error instanceof Error ? error.message : '商品状态更新失败；管理操作需要 product:manage 权限。';
  } finally {
    commerceBusy.value = false;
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

function initializeLesson(id: string) {
  if (id === 'jvm') void loadJvmMetrics();
  if (id === 'logging') void loadLogs(1);
  if (id === 'seckill' || id === 'transactions' || id === 'commerce') void refreshCommerce();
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
const commerceLesson: BackendLesson = {
  title: '电商完整流程',
  summary: '从商品展示、购物车、确认订单、库存预留、支付到账本核对，以及超时取消和库存释放，体验跨微服务的完整业务链路。',
  steps: ['浏览在售商品并加入购物车。', '确认订单后观察订单 Outbox、RabbitMQ 和库存服务的异步预留结果。', '库存预留成功后为待支付订单付款，刷新订单与复式账本。', '在截止时间前取消订单，或观察超时任务释放库存。'],
  configTitle: '本地服务',
  config: 'IDEA 启动 Gateway、Product、Cart、Order、Inventory、Payment 服务；Docker Compose 只启动 MySQL、Nacos、Redis 和 RabbitMQ。',
  codeTitle: '业务链路',
  code: '商品 → 购物车 → 订单 Outbox → RabbitMQ → 库存预留 → 支付 Outbox → 订单 PAID；取消与超时通过 Outbox 释放库存。',
  notes: ['演示钱包不是实际支付渠道。', '需要对商品进行上下架时使用具有 product:manage 权限的管理员账号。'],
};
const emptyGuide: BackendLessonGuide = {
  files: [],
  verify: [],
  pitfalls: [],
  exercises: [],
};
const lesson = computed(() => {
  if (moduleId.value === 'commerce') return commerceLesson;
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
      <p class="text-sm text-primary">{{ moduleId === 'commerce' ? '功能示例' : 'Spring Cloud 后端教程' }}</p>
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

    <section v-if="lesson.designRationale?.length || lesson.alternatives?.length" class="space-y-6 rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <div v-if="lesson.designRationale?.length">
        <h2 class="text-lg font-semibold">为什么这样设计</h2>
        <p class="mt-1 text-sm text-muted-foreground">先看每个技术选择保护的业务不变量，再看它带来的代价和边界。</p>
        <div class="mt-4 overflow-x-auto rounded-md border border-border">
          <table class="w-full min-w-[760px] text-left text-sm">
            <thead class="bg-muted text-muted-foreground">
              <tr><th class="p-3">设计选择</th><th class="p-3">为什么</th><th class="p-3">代价与边界</th></tr>
            </thead>
            <tbody>
              <tr v-for="item in lesson.designRationale" :key="item.decision" class="border-t border-border align-top">
                <th scope="row" class="p-3 font-medium">{{ item.decision }}</th>
                <td class="p-3 leading-6 text-muted-foreground">{{ item.reason }}</td>
                <td class="p-3 leading-6 text-muted-foreground">{{ item.tradeoff }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div v-if="lesson.alternatives?.length">
        <h2 class="text-lg font-semibold">其他方案对比</h2>
        <p class="mt-1 text-sm text-muted-foreground">没有适合所有流量和一致性要求的单一方案；按业务约束选择，并用压测和故障演练验证。</p>
        <div class="mt-4 overflow-x-auto rounded-md border border-border">
          <table class="w-full min-w-[900px] text-left text-sm">
            <thead class="bg-muted text-muted-foreground">
              <tr><th class="p-3">方案</th><th class="p-3">优点</th><th class="p-3">代价 / 风险</th><th class="p-3">适用场景</th></tr>
            </thead>
            <tbody>
              <tr v-for="item in lesson.alternatives" :key="item.option" class="border-t border-border align-top">
                <th scope="row" class="p-3 font-medium">{{ item.option }}</th>
                <td class="p-3 leading-6 text-muted-foreground">{{ item.advantage }}</td>
                <td class="p-3 leading-6 text-muted-foreground">{{ item.downside }}</td>
                <td class="p-3 leading-6 text-muted-foreground">{{ item.whenToUse }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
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

    <section v-if="['seckill', 'transactions', 'commerce', 'cache-defense', 'elasticsearch'].includes(moduleId)" class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="font-semibold">后端处理流程图</h2>
      <div v-if="moduleId === 'seckill'" class="mt-4 grid gap-3 text-center text-sm sm:grid-cols-2 xl:grid-cols-4">
        <div class="rounded-md border border-border bg-muted p-3"><strong>1. 商品 / 购物车</strong><br />product-service、cart-service<br /><span class="text-xs text-muted-foreground">只传商品 ID 和数量</span></div>
        <div class="rounded-md border border-border p-3"><strong>2. 订单确认</strong><br />order-service 本地事务<br /><span class="text-xs text-muted-foreground">订单快照 + Outbox</span></div>
        <div class="rounded-md border border-primary/40 bg-primary/5 p-3"><strong>3. Outbox Relay</strong><br />RabbitMQ 持久队列<br /><span class="text-xs text-muted-foreground">Confirm 后标已发布</span></div>
        <div class="rounded-md border border-border p-3"><strong>4. Redis Lua 闸门</strong><br />inventory-service<br /><span class="text-xs text-muted-foreground">全实例限制在途事务数</span></div>
        <div class="rounded-md border border-border p-3"><strong>5. 库存本地事务</strong><br />排序锁行、全量校验<br /><span class="text-xs text-muted-foreground">MySQL 才是库存权威</span></div>
        <div class="rounded-md border border-primary/40 bg-primary/5 p-3"><strong>6. 支付请求</strong><br />PAYMENT_PROCESSING + Outbox<br /><span class="text-xs text-muted-foreground">命令可重试、不丢失</span></div>
        <div class="rounded-md border border-border p-3"><strong>7. 资金事务</strong><br />买家扣款 + 商户入账<br /><span class="text-xs text-muted-foreground">复式流水 + 支付 Outbox</span></div>
        <div class="rounded-md border border-border p-3"><strong>8. 订单完成 / 超时取消</strong><br />PAID + 库存 commit<br /><span class="text-xs text-muted-foreground">或 CANCELLED + 库存 release</span></div>
      </div>
      <div v-else-if="moduleId === 'transactions'" class="mt-4 grid gap-3 text-center text-sm md:grid-cols-5">
        <div class="rounded-md border border-border bg-muted p-3">付款请求<br />订单状态 CAS</div><div class="rounded-md border border-border p-3">状态 + 支付命令<br />同事务写 Outbox</div><div class="rounded-md border border-primary/40 bg-primary/5 p-3">支付服务事务<br />借方扣款 + 商户入账 + 双分录</div><div class="rounded-md border border-border p-3">支付 Outbox<br />Confirm + RabbitMQ</div><div class="rounded-md border border-border p-3">结果消费去重<br />订单 PAID + 库存确认</div>
      </div>
      <div v-else-if="moduleId === 'commerce'" class="mt-4 grid gap-3 text-center text-sm sm:grid-cols-2 xl:grid-cols-4">
        <div class="rounded-md border border-border bg-muted p-3">商品 / 购物车<br />Product + Cart</div><div class="rounded-md border border-border p-3">订单 + Outbox<br />订单库本地事务</div><div class="rounded-md border border-primary/40 bg-primary/5 p-3">RabbitMQ + 库存预留<br />库存服务幂等消费</div><div class="rounded-md border border-border p-3">支付 + 复式账本<br />超时取消 / 释放库存</div>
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
          <h2 class="text-lg font-semibold">业务审计日志</h2>
          <p class="mt-1 text-sm text-muted-foreground">记录业务操作和处理结果；访问接口要求 user:list 管理权限。</p>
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
            <tr v-if="!loadingLogs && logRows.length === 0"><td colspan="5" class="p-6 text-center text-muted-foreground">暂无日志。</td></tr>
          </tbody>
        </table>
      </div>
      <div class="mt-4 flex items-center justify-between text-sm text-muted-foreground">
        <span>共 {{ logTotal }} 条，第 {{ logPage }} 页</span>
        <div class="flex gap-2"><button class="rounded border border-border px-3 py-1 disabled:opacity-40" :disabled="logPage <= 1 || loadingLogs" @click="loadLogs(logPage - 1)">上一页</button><button class="rounded border border-border px-3 py-1 disabled:opacity-40" :disabled="logPage * 10 >= logTotal || loadingLogs" @click="loadLogs(logPage + 1)">下一页</button></div>
      </div>
    </section>

    <section v-if="moduleId === 'seckill' || moduleId === 'commerce'" class="space-y-5 rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div><h2 class="text-lg font-semibold">生产式电商业务闭环</h2><p class="mt-1 text-sm text-muted-foreground">秒杀与普通购买共用下单、库存、支付、取消链路。先登录，再加入商品、确认订单并使用演示钱包付款。</p></div>
        <button type="button" class="rounded-md border border-border px-3 py-2 text-sm disabled:opacity-50" :disabled="commerceBusy" @click="refreshCommerce">{{ commerceBusy ? '刷新中…' : '刷新商品 / 订单 / 账本' }}</button>
      </div>
      <p v-if="commerceError" class="rounded-md bg-destructive/10 p-3 text-sm text-destructive">{{ commerceError }}</p>
      <p v-if="commerceMessage" class="rounded-md bg-primary/10 p-3 text-sm">{{ commerceMessage }}</p>

      <div class="grid gap-5 xl:grid-cols-[minmax(0,2fr)_minmax(280px,1fr)]">
        <div>
          <div class="mb-3 flex items-center justify-between"><h3 class="font-semibold">商品展示与上下架</h3><span class="text-xs text-muted-foreground">管理员商品管理需要 product:manage</span></div>
          <div class="grid gap-3 md:grid-cols-2">
            <article v-for="product in storeProducts" :key="product.id" class="rounded-md border border-border p-4">
              <div class="flex items-start justify-between gap-2"><div><h4 class="font-medium">{{ product.name }}</h4><p class="text-xs text-muted-foreground">{{ product.sku }} · 商品 #{{ product.id }}</p></div><span class="rounded bg-muted px-2 py-1 text-xs">{{ product.status }}</span></div>
              <p class="mt-2 min-h-10 text-sm text-muted-foreground">{{ product.description }}</p>
              <p class="mt-3 text-lg font-semibold">¥ {{ Number(product.price).toFixed(2) }}</p>
              <p class="mt-1 text-xs text-muted-foreground">库存：{{ productStocks.find((stock) => stock.productId === product.id)?.available ?? 0 }} 可售 · {{ productStocks.find((stock) => stock.productId === product.id)?.reserved ?? 0 }} 预留 · 价格版本 {{ product.priceVersion }}</p>
              <div class="mt-3 flex gap-2">
                <button v-if="product.status === 'ACTIVE'" type="button" class="rounded-md bg-primary px-3 py-2 text-sm text-primary-foreground disabled:opacity-50" :disabled="commerceBusy" @click="addToCart(product)">加入购物车</button>
                <button v-if="canManageProducts" type="button" class="rounded-md border border-border px-3 py-2 text-sm disabled:opacity-50" :disabled="commerceBusy" @click="toggleProduct(product)">{{ product.status === 'ACTIVE' ? '下架' : '上架' }}</button>
              </div>
            </article>
            <p v-if="!commerceBusy && storeProducts.length === 0" class="rounded-md border border-dashed border-border p-5 text-sm text-muted-foreground">没有可展示商品。请确认商品服务已启动，并检查当前账号权限。</p>
          </div>
        </div>

        <aside class="rounded-md border border-border p-4">
          <div class="flex items-center justify-between"><h3 class="font-semibold">购物车</h3><span class="text-sm text-muted-foreground">¥ {{ cartTotal.toFixed(2) }}</span></div>
          <div v-if="storeCart.length" class="mt-3 space-y-3">
            <div v-for="line in storeCart" :key="line.productId" class="flex items-center justify-between gap-3 border-b border-border pb-3 text-sm">
              <div class="min-w-0"><p class="truncate">{{ storeProducts.find((product) => product.id === line.productId)?.name ?? `商品 #${line.productId}` }}</p><p class="text-xs text-muted-foreground">¥ {{ Number(storeProducts.find((product) => product.id === line.productId)?.price ?? 0).toFixed(2) }}</p></div>
              <div class="flex shrink-0 items-center gap-2"><button type="button" class="rounded border border-border px-2 py-1" :disabled="commerceBusy" @click="setCartQuantity(line, line.quantity - 1)">−</button><span>{{ line.quantity }}</span><button type="button" class="rounded border border-border px-2 py-1" :disabled="commerceBusy || line.quantity >= 99" @click="setCartQuantity(line, line.quantity + 1)">+</button></div>
            </div>
            <button type="button" class="w-full rounded-md bg-primary px-4 py-2 text-sm font-medium text-primary-foreground disabled:opacity-50" :disabled="commerceBusy || storeCart.length === 0 || hasActiveCheckout" @click="confirmCommerceOrder">{{ hasActiveCheckout ? '请先处理未完成订单' : '确认订单' }}</button>
            <p class="text-xs leading-5 text-muted-foreground">服务端以商品服务的当前价格为准，不采信购物车价格。一个用户同时只保留一张未完成订单，避免重复提交和异步清购物车造成重复购买。</p>
          </div>
          <p v-else class="mt-4 text-sm text-muted-foreground">购物车为空。加入商品后确认下单。</p>
          <div class="mt-5 border-t border-border pt-4">
            <h4 class="font-medium">演示钱包</h4>
            <p v-if="commerceWallet" class="mt-2 text-sm">{{ commerceWallet.ownerName }} · {{ commerceWallet.accountNo }}</p>
            <p v-if="commerceWallet" class="text-xl font-semibold">¥ {{ Number(commerceWallet.balance).toFixed(2) }}</p>
            <p class="mt-1 text-xs leading-5 text-muted-foreground">这是本地教学钱包，不是真实支付渠道。支付服务在同一事务内扣买家、入商户账并写双分录与 Outbox。</p>
          </div>
        </aside>
      </div>

      <div class="border-t border-border pt-4">
        <h3 class="mb-3 font-semibold">我的订单与支付状态</h3>
        <div class="space-y-3">
          <article v-for="orderItem in commerceOrders" :key="orderItem.orderNo" class="rounded-md border border-border p-4">
            <div class="flex flex-wrap items-center justify-between gap-3"><div><p class="font-medium">{{ orderItem.orderNo }} <span class="ml-2 rounded bg-muted px-2 py-1 text-xs">{{ orderItem.status }}</span></p><p class="mt-1 text-xs text-muted-foreground">创建于 {{ orderItem.createdAt }} · 截止 {{ orderItem.paymentDeadline ?? '—' }}</p></div><div class="flex items-center gap-2"><strong>¥ {{ Number(orderItem.totalAmount).toFixed(2) }}</strong><button v-if="orderItem.status === 'PENDING_PAYMENT'" type="button" class="rounded-md bg-primary px-3 py-2 text-sm text-primary-foreground disabled:opacity-50" :disabled="commerceBusy" @click="payCommerceOrder(orderItem)">付款</button><button v-if="orderItem.status === 'PENDING_PAYMENT'" type="button" class="rounded-md border border-border px-3 py-2 text-sm disabled:opacity-50" :disabled="commerceBusy" @click="cancelOrder(orderItem)">取消</button></div></div>
            <p class="mt-2 text-xs text-muted-foreground">{{ orderItem.items.map((item) => `${item.name} × ${item.quantity}（¥${Number(item.price).toFixed(2)}）`).join('；') }}</p>
          </article>
          <p v-if="commerceOrders.length === 0" class="text-sm text-muted-foreground">暂无订单。服务端订单只在库存预留成功后清空购物车。</p>
        </div>
      </div>

      <details class="rounded-md border border-border p-4">
        <summary class="cursor-pointer font-medium">查看支付双分录账本（最近 50 条）</summary>
        <div class="mt-3 overflow-x-auto"><table class="w-full min-w-[620px] text-left text-sm"><thead class="border-b border-border text-muted-foreground"><tr><th class="p-2">时间</th><th class="p-2">支付单</th><th class="p-2">科目</th><th class="p-2">分录类型</th><th class="p-2">金额（负数为支出）</th></tr></thead><tbody><tr v-for="(entry, index) in commerceLedger" :key="`${entry.paymentNo}-${entry.accountNo}-${index}`" class="border-b border-border/70"><td class="p-2">{{ entry.createdAt }}</td><td class="p-2">{{ entry.paymentNo }}</td><td class="p-2">{{ entry.accountNo }}</td><td class="p-2">{{ entry.entryType }}</td><td class="p-2">{{ Number(entry.amount).toFixed(2) }}</td></tr><tr v-if="commerceLedger.length === 0"><td colspan="5" class="p-4 text-center text-muted-foreground">还没有支付分录。</td></tr></tbody></table></div>
      </details>
      <div class="rounded-md bg-muted p-4 text-sm leading-6 text-muted-foreground">
        <p><strong class="text-foreground">生产链路：</strong>订单与库存预留命令同事务写入订单 Outbox；Relay 收到 RabbitMQ Confirm 后标记已投递。库存服务幂等消费、按 SKU 排序锁行并一次性预留，结果再通过库存 Outbox 回传。</p>
        <p class="mt-2">付款服务先让订单状态 CAS 到 PAYMENT_PROCESSING，再在支付库事务中完成扣款、商户入账、双分录和支付 Outbox。支付成功事件促使订单变 PAID，并发出库存确认命令；超时任务只取消仍处于 PENDING_PAYMENT 的订单，释放库存也走 Outbox。</p>
        <p class="mt-2">Outbox + 至少一次投递 + 消费去重不等于“消息只发一次”。本地示例的五个服务暂共用一套 MySQL 实例和 schema，但表独立、跨服务只走 HTTP/MQ；生产应分库、分账号，并配置死信队列、告警、对账、密钥轮换和外部支付渠道回调验签。</p>
      </div>
    </section>

    <section v-if="moduleId === 'transactions'" class="space-y-4 rounded-lg border border-primary/30 bg-card p-5 text-card-foreground">
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div><h2 class="text-lg font-semibold">电商支付账户与不可变分录</h2><p class="mt-1 text-sm text-muted-foreground">在“秒杀实战”菜单完成商品购买后，这里核对买家余额与支付服务的复式账本。</p></div>
        <button type="button" class="rounded-md border border-border px-3 py-2 text-sm" :disabled="commerceBusy" @click="refreshCommerce">刷新支付主账</button>
      </div>
      <p v-if="commerceError" class="rounded-md bg-destructive/10 p-3 text-sm text-destructive">{{ commerceError }}</p>
      <article v-if="commerceWallet" class="max-w-md rounded-md border border-border p-4"><p class="text-sm text-muted-foreground">{{ commerceWallet.ownerName }} · {{ commerceWallet.accountNo }}</p><p class="mt-2 text-2xl font-semibold">¥ {{ Number(commerceWallet.balance).toFixed(2) }}</p><p class="mt-1 text-xs text-muted-foreground">主账版本 {{ commerceWallet.version }} · 支付事务失败会回滚余额和账本分录</p></article>
      <div class="overflow-x-auto rounded-md border border-border"><table class="w-full min-w-[620px] text-left text-sm"><thead class="bg-muted text-muted-foreground"><tr><th class="p-3">时间</th><th class="p-3">支付单</th><th class="p-3">账户</th><th class="p-3">借/贷</th><th class="p-3">金额</th></tr></thead><tbody><tr v-for="(entry, index) in commerceLedger" :key="`${entry.paymentNo}-${entry.accountNo}-${index}`" class="border-t border-border"><td class="p-3">{{ entry.createdAt }}</td><td class="p-3">{{ entry.paymentNo }}</td><td class="p-3">{{ entry.accountNo }}</td><td class="p-3">{{ entry.entryType }}</td><td class="p-3">{{ Number(entry.amount).toFixed(2) }}</td></tr><tr v-if="commerceLedger.length === 0" class="border-t border-border"><td colspan="5" class="p-5 text-center text-muted-foreground">暂无支付分录，先前往秒杀实战页面完成下单和付款。</td></tr></tbody></table></div>
      <p class="text-xs leading-5 text-muted-foreground">一次成功支付必须同时生成买家负数借方和商户正数贷方，金额合计为 0。这个本地演示钱包不是实际收单渠道；真实支付还需要回调验签、重放保护、退款冲正和渠道对账。</p>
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
