<script setup lang="ts">
import { computed, onMounted, onUnmounted, shallowRef, useTemplateRef } from 'vue';

import {
  Button,
  Empty,
  Input,
  Popconfirm,
  Tag,
  message,
} from 'ant-design-vue';

import {
  createCodeSnippetApi,
  deleteCodeSnippetApi,
  getCodeSnippetsApi,
  updateCodeSnippetApi,
} from '#/api/core/code-snippets';
import type { CodeSnippet, CodeSnippetPage, CodeSnippetSave } from '#/api/core/code-snippets';

import CodeEditor from './components/CodeEditor.vue';
import ConsoleOutput from './components/ConsoleOutput.vue';
import { runCodeInSandbox, suggestCodeImprovements } from './code-sandbox';
import type { CodeRunResult } from './code-sandbox';

const initialCode = `const numbers = [1, 2, 3, 4];
const doubled = numbers.map((number) => number * 2);

console.log('原数组：', numbers);
console.log('乘以 2：', doubled);`;

const editor = useTemplateRef<InstanceType<typeof CodeEditor>>('editor');
const title = shallowRef('数组 map 示例');
const description = shallowRef('使用 map 创建一个新数组，并输出转换结果。');
const sourceCode = shallowRef(initialCode);
const snippets = shallowRef<CodeSnippet[]>([]);
const snippetPage = shallowRef<CodeSnippetPage | null>(null);
const selectedSnippetId = shallowRef<number | null>(null);
const keyword = shallowRef('');
const currentPage = shallowRef(1);
const listBusy = shallowRef(false);
const saveBusy = shallowRef(false);
const executionState = shallowRef<'idle' | 'running' | 'success' | 'error' | 'timeout' | 'cancelled'>('idle');
const runResult = shallowRef<CodeRunResult | null>(null);
const syntaxErrors = shallowRef<string[]>([]);
const activeRun = shallowRef<ReturnType<typeof runCodeInSandbox> | null>(null);

const optimizationSuggestions = computed(() => suggestCodeImprovements(sourceCode.value));
const statusLabel = computed(() => {
  if (executionState.value === 'running') return '正在运行';
  if (executionState.value === 'success') return '运行成功';
  if (executionState.value === 'error') return '运行失败';
  if (executionState.value === 'timeout') return '运行超时';
  if (executionState.value === 'cancelled') return '已停止';
  return '等待运行';
});

function getErrorMessage(error: unknown): string {
  if (typeof error === 'string' && error.trim()) return error;
  if (error && typeof error === 'object') {
    const value = error as { message?: unknown; name?: unknown; reason?: unknown };
    if (typeof value.message === 'string' && value.message.trim()) {
      return typeof value.name === 'string' && value.name.trim()
        ? `${value.name}: ${value.message}`
        : value.message;
    }
    if (typeof value.reason === 'string' && value.reason.trim()) return value.reason;
    try {
      const serialized = JSON.stringify(error);
      if (serialized && serialized !== '{}') return serialized;
    } catch {
      // 非 JSON 异常对象继续使用 String() 转换，避免丢失底层错误信息。
    }
  }
  const fallback = String(error);
  return fallback && fallback !== '[object Object]' ? fallback : '未知编译异常';
}

async function loadSnippets(page = currentPage.value) {
  listBusy.value = true;
  try {
    const response = await getCodeSnippetsApi(page, 8, keyword.value.trim());
    snippetPage.value = response;
    snippets.value = response.items;
    currentPage.value = response.page;
  } catch (error) {
    message.error(error instanceof Error ? error.message : '代码记录加载失败');
  } finally {
    listBusy.value = false;
  }
}

function startNewSnippet() {
  selectedSnippetId.value = null;
  title.value = '';
  description.value = '';
  sourceCode.value = initialCode;
  runResult.value = null;
  syntaxErrors.value = [];
  executionState.value = 'idle';
  editor.value?.focus();
}

function openSnippet(snippet: CodeSnippet) {
  selectedSnippetId.value = snippet.id;
  title.value = snippet.title;
  description.value = snippet.description;
  sourceCode.value = snippet.sourceCode;
  if (snippet.language === 'typescript') {
    message.warning('这是旧版 TypeScript 记录；当前练习台只运行 JavaScript，请先移除类型标注。');
  }
  runResult.value = null;
  syntaxErrors.value = [];
  executionState.value = 'idle';
}

async function saveSnippet() {
  if (!title.value.trim()) {
    message.warning('请先填写代码标题');
    return;
  }
  saveBusy.value = true;
  const payload: CodeSnippetSave = {
    title: title.value.trim(),
    description: description.value.trim(),
    language: 'javascript',
    sourceCode: sourceCode.value,
  };
  try {
    if (selectedSnippetId.value === null) {
      const saved = await createCodeSnippetApi(payload);
      selectedSnippetId.value = saved.id;
      message.success('代码已保存');
    } else {
      await updateCodeSnippetApi(selectedSnippetId.value, payload);
      message.success('代码已更新');
    }
    await loadSnippets(1);
  } catch (error) {
    message.error(error instanceof Error ? error.message : '代码保存失败');
  } finally {
    saveBusy.value = false;
  }
}

async function removeSnippet(snippet: CodeSnippet) {
  try {
    await deleteCodeSnippetApi(snippet.id);
    if (selectedSnippetId.value === snippet.id) startNewSnippet();
    const nextPage = snippets.value.length === 1 && currentPage.value > 1
      ? currentPage.value - 1
      : currentPage.value;
    await loadSnippets(nextPage);
    message.success('代码记录已删除');
  } catch (error) {
    message.error(error instanceof Error ? error.message : '代码删除失败');
  }
}

async function runCode() {
  runResult.value = null;
  syntaxErrors.value = [];
  executionState.value = 'running';
  try {
    const checked = await editor.value?.validateCode();
    if (!checked) throw new Error('代码编辑器尚未就绪');
    if (checked.errors.length > 0) {
      syntaxErrors.value = checked.errors;
      executionState.value = 'error';
      return;
    }

    const sandbox = runCodeInSandbox(checked.javascript);
    activeRun.value = sandbox;
    const result = await sandbox.promise;
    runResult.value = result;
    executionState.value = result.status;
  } catch (error) {
    syntaxErrors.value = [`JavaScript 语法检查失败：${getErrorMessage(error)}`];
    executionState.value = 'error';
  } finally {
    activeRun.value = null;
  }
}

function stopCode() {
  activeRun.value?.cancel();
}

function onSearch() {
  void loadSnippets(1);
}

function onPreviousPage() {
  if (currentPage.value > 1) void loadSnippets(currentPage.value - 1);
}

function onNextPage() {
  const totalPages = snippetPage.value?.totalPages ?? 0;
  if (currentPage.value < totalPages) void loadSnippets(currentPage.value + 1);
}

onMounted(() => void loadSnippets());
onUnmounted(() => activeRun.value?.cancel());
</script>

<template>
  <main class="space-y-5 p-4 text-foreground sm:p-6">
    <header class="flex flex-wrap items-start justify-between gap-3">
      <div>
        <p class="text-sm font-medium text-primary">JavaScript 实践</p>
        <h1 class="mt-1 text-2xl font-semibold">代码练习台</h1>
        <p class="mt-2 max-w-3xl text-sm leading-6 text-muted-foreground">
          编写代码、查看结果和诊断信息，并保存自己的练习记录。代码只在本机浏览器隔离环境中执行。
        </p>
      </div>
      <Tag color="blue">Monaco 编辑器</Tag>
    </header>

    <div class="grid gap-5 2xl:grid-cols-[minmax(0,1fr)_320px]">
      <section class="min-w-0 space-y-4">
        <article class="space-y-3 rounded-xl border border-border bg-card p-4 text-card-foreground sm:p-5">
          <div class="grid gap-3">
            <label class="space-y-1.5 text-sm">
              <span class="font-medium">标题</span>
              <Input v-model:value="title" :maxlength="120" placeholder="例如：递归实现数组拍平" />
            </label>
          </div>
          <label class="block space-y-1.5 text-sm">
            <span class="font-medium">描述</span>
            <Input.TextArea
              v-model:value="description"
              :maxlength="2000"
              :rows="2"
              placeholder="记录题目、思路或需要复习的知识点"
            />
          </label>
        </article>

        <article class="overflow-hidden rounded-xl border border-border bg-card text-card-foreground">
          <div class="flex flex-wrap items-center justify-between gap-3 border-b border-border px-4 py-3">
            <div class="flex items-center gap-2 text-sm">
              <span class="font-semibold">编辑器</span>
              <Tag>JavaScript</Tag>
              <span class="hidden text-xs text-muted-foreground sm:inline">Ctrl + Space 查看补全</span>
            </div>
            <div class="flex flex-wrap items-center gap-2">
              <Button @click="startNewSnippet">新建</Button>
              <Button :loading="saveBusy" type="primary" @click="saveSnippet">
                保存代码
              </Button>
              <Button v-if="executionState === 'running'" danger @click="stopCode">
                停止
              </Button>
              <Button v-else type="primary" @click="runCode">
                运行代码
              </Button>
            </div>
          </div>
          <CodeEditor
            ref="editor"
            v-model="sourceCode"
          />
          <div class="flex flex-wrap items-center justify-between gap-2 border-t border-border px-4 py-2 text-xs text-muted-foreground">
            <span>自动补全、语法高亮、JavaScript 语法检查 · 最长运行 3 秒</span>
            <span>{{ statusLabel }}<template v-if="runResult?.elapsedMs"> · {{ runResult.elapsedMs }} ms</template></span>
          </div>
        </article>

        <section class="rounded-xl border border-border bg-card p-4 text-card-foreground sm:p-5">
          <div class="flex items-center justify-between gap-3">
            <h2 class="font-semibold">执行结果</h2>
            <Tag v-if="executionState === 'success'" color="success">成功</Tag>
            <Tag v-else-if="executionState === 'running'" color="processing">运行中</Tag>
            <Tag v-else-if="executionState === 'error' || executionState === 'timeout'" color="error">{{ statusLabel }}</Tag>
            <Tag v-else-if="executionState === 'cancelled'" color="default">已停止</Tag>
          </div>

          <div v-if="syntaxErrors.length > 0 || runResult?.error || (runResult?.consoleErrors.length ?? 0) > 0" class="mt-3 rounded-lg border border-red-500/30 bg-red-500/5 p-3 text-sm text-red-700 dark:text-red-300">
            <h3 class="font-semibold">{{ syntaxErrors.length > 0 ? 'JavaScript 语法错误' : '运行时错误' }}</h3>
            <ul v-if="syntaxErrors.length > 0" class="mt-2 list-disc space-y-1 pl-5">
              <li v-for="(error, index) in syntaxErrors" :key="index">{{ error }}</li>
            </ul>
            <ConsoleOutput
              v-if="(runResult?.consoleErrors.length ?? 0) > 0"
              class="mt-2"
              :entries="runResult?.consoleErrors ?? []"
            />
            <pre v-if="runResult?.error" class="mt-2 max-h-48 overflow-auto whitespace-pre-wrap font-mono text-xs">{{ runResult.error }}</pre>
          </div>

          <ConsoleOutput
            class="mt-3"
            :entries="runResult?.logs ?? []"
            :return-value="runResult?.returnValue"
          />

          <div v-if="executionState === 'success' || executionState === 'error'" class="mt-4">
            <h3 class="text-sm font-semibold">代码优化建议 <span class="font-normal text-muted-foreground">· 本地规则检查</span></h3>
            <ul class="mt-2 space-y-1.5 text-sm text-muted-foreground">
              <li v-for="(suggestion, index) in optimizationSuggestions" :key="index" class="flex gap-2">
                <span class="text-primary">{{ index + 1 }}.</span><span>{{ suggestion }}</span>
              </li>
            </ul>
          </div>
        </section>
      </section>

      <aside class="min-w-0">
        <section class="rounded-xl border border-border bg-card p-4 text-card-foreground sm:p-5">
          <div class="flex items-center justify-between gap-2">
            <div>
              <h2 class="font-semibold">我的代码</h2>
              <p class="mt-1 text-xs text-muted-foreground">保存后仅本人可查看和编辑</p>
            </div>
            <Button size="small" @click="startNewSnippet">新建</Button>
          </div>
          <div class="mt-4 flex gap-2">
            <Input v-model:value="keyword" placeholder="搜索标题或描述" @press-enter="onSearch" />
            <Button @click="onSearch">搜索</Button>
          </div>

          <div v-if="listBusy" class="py-10 text-center text-sm text-muted-foreground">正在加载…</div>
          <Empty v-else-if="snippets.length === 0" class="py-6" description="还没有保存代码" />
          <ul v-else class="mt-3 space-y-2">
            <li v-for="snippet in snippets" :key="snippet.id">
              <div
                class="group flex items-start gap-2 rounded-lg border p-3 transition-colors"
                :class="selectedSnippetId === snippet.id ? 'border-primary/50 bg-primary/5' : 'border-border hover:bg-accent'"
              >
                <button type="button" class="min-w-0 flex-1 text-left" @click="openSnippet(snippet)">
                  <span class="flex items-center gap-2">
                    <span class="truncate text-sm font-medium">{{ snippet.title }}</span>
                    <Tag class="m-0 shrink-0" :color="snippet.language === 'typescript' ? 'blue' : 'default'">
                      {{ snippet.language === 'typescript' ? '旧 TS' : 'JS' }}
                    </Tag>
                  </span>
                  <span class="mt-1 block line-clamp-2 text-xs leading-5 text-muted-foreground">
                    {{ snippet.description || '暂无描述' }}
                  </span>
                  <span class="mt-2 block text-[11px] text-muted-foreground">更新于 {{ snippet.updatedAt.replace('T', ' ').slice(0, 16) }}</span>
                </button>
                <Popconfirm title="确定删除这条代码记录？" @confirm="removeSnippet(snippet)">
                  <Button aria-label="删除代码记录" class="shrink-0 opacity-70 group-hover:opacity-100" danger type="text" size="small">
                    删除
                  </Button>
                </Popconfirm>
              </div>
            </li>
          </ul>

          <div v-if="(snippetPage?.total ?? 0) > 0" class="mt-4 flex items-center justify-between border-t border-border pt-3 text-xs text-muted-foreground">
            <span>共 {{ snippetPage?.total }} 条 · 第 {{ currentPage }} / {{ snippetPage?.totalPages }} 页</span>
            <div class="flex gap-1">
              <Button size="small" :disabled="currentPage <= 1" @click="onPreviousPage">上一页</Button>
              <Button size="small" :disabled="currentPage >= (snippetPage?.totalPages ?? 0)" @click="onNextPage">下一页</Button>
            </div>
          </div>
        </section>

        <section class="mt-4 rounded-xl border border-border bg-muted/40 p-4 text-sm leading-6 text-muted-foreground">
          <h2 class="font-semibold text-foreground">运行边界</h2>
          <p class="mt-2">JS/TS 在浏览器隔离的 iframe 与 Worker 中运行，最长 3 秒；不会在 Spring 服务执行，也不能访问页面 DOM 或网络接口。</p>
          <p class="mt-2">优化建议由本地规则给出，不会把练习源码发送给第三方 AI。</p>
        </section>
      </aside>
    </div>
  </main>
</template>
