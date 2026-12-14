<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue';
import { Button, message, Select, Textarea } from 'ant-design-vue';
import type { SelectValue } from 'ant-design-vue/es/select';

import {
  continueAiMessageApi,
  editAiMessageApi,
  getAiBranchesApi,
  getAiConversationsApi,
  getAiMessagesApi,
  sendAiMessageApi,
  stopAiMessageApi,
} from '#/api/core/ai';
import type { AiBranch, AiConversation, AiEvent, AiMessage } from '#/api/core/ai';

const conversations = shallowRef<AiConversation[]>([]);
const branches = shallowRef<AiBranch[]>([]);
const messages = shallowRef<AiMessage[]>([]);
const currentConversationId = shallowRef<string | null>(null);
const currentBranchId = shallowRef<string | null>(null);
const prompt = shallowRef('');
const editMessageId = shallowRef<string | null>(null);
const editDraft = shallowRef('');
const activeMessageId = shallowRef<string | null>(null);
const busy = shallowRef(false);
const streamController = shallowRef<AbortController | null>(null);
let streamSequence = 0;
let activeStreamSequence = 0;
const sourceText = shallowRef('等待 Dify 返回检索来源');

// Stop must remain available while the SSE response is being established, before the
// backend has sent the assistant message ID.
const canStop = computed(() => busy.value);

function isHttpSourceUrl(value: string) {
  return /^https?:\/\//i.test(value);
}

function sourceModeLabel(mode?: string) {
  if (mode === 'KNOWLEDGE_BASE') return '知识库命中';
  if (mode === 'WEB_SEARCH') return '知识库未命中，已联网搜索';
  if (mode === 'NONE') return '没有可引用来源';
  return '已取得检索来源';
}

function messageStatusLabel(status: AiMessage['status']) {
  const labels: Record<AiMessage['status'], string> = {
    RUNNING: '生成中',
    STOPPING: '已停止',
    DONE: '已完成',
    STOPPED: '已停止',
    FAILED: '失败',
  };
  return labels[status];
}

async function loadConversations() {
  conversations.value = await getAiConversationsApi();
}

async function selectConversation(item: AiConversation) {
  if (busy.value) return;
  currentConversationId.value = item.id;
  await loadBranches(item.id, item.activeBranchId);
}

async function loadBranches(conversationId: string, preferredBranchId: string | null) {
  const loadedBranches = await getAiBranchesApi(conversationId);
  if (currentConversationId.value !== conversationId) return;
  branches.value = loadedBranches;
  const selected =
    branches.value.find((branch) => branch.id === preferredBranchId) ?? branches.value.at(-1);
  currentBranchId.value = selected?.id ?? null;
  await loadMessages();
}

async function loadMessages() {
  const conversationId = currentConversationId.value;
  const branchId = currentBranchId.value;
  if (!conversationId || !branchId) {
    messages.value = [];
    return;
  }
  const loadedMessages = await getAiMessagesApi(conversationId, branchId);
  if (currentConversationId.value !== conversationId || currentBranchId.value !== branchId) return;
  messages.value = loadedMessages;
  const lastSourceMessage = messages.value.toReversed().find((item) => item.sources?.length);
  sourceText.value = lastSourceMessage?.sources?.length
    ? `${lastSourceMessage.sources.length} 条持久化引用`
    : '当前分支暂无已保存引用';
}

function handleBranchChange(value: SelectValue) {
  currentBranchId.value =
    typeof value === 'string' || typeof value === 'number' ? String(value) : null;
  void loadMessages();
}

function newConversation() {
  if (busy.value) return;
  currentConversationId.value = null;
  currentBranchId.value = null;
  branches.value = [];
  messages.value = [];
  prompt.value = '';
  sourceText.value = '等待 Dify 返回检索来源';
}

function streamHandlers(sequence: number) {
  const isCurrentStream = () => activeStreamSequence === sequence;
  return {
    onStart(event: AiEvent) {
      if (!isCurrentStream()) return;
      if (event.conversationId) currentConversationId.value = event.conversationId;
      if (event.branchId) currentBranchId.value = event.branchId;
      if (event.assistantMessageId) activeMessageId.value = event.assistantMessageId;
      const now = new Date().toISOString();
      const optimistic: AiMessage[] = [...messages.value];
      if (event.userMessageId && !optimistic.some((item) => item.id === event.userMessageId)) {
        optimistic.push({
          id: event.userMessageId,
          branchId: event.branchId ?? '',
          parentMessageId: null,
          role: 'USER',
          content: event.prompt ?? '',
          status: 'DONE',
          createdAt: now,
        });
      }
      if (
        event.assistantMessageId &&
        !optimistic.some((item) => item.id === event.assistantMessageId)
      ) {
        optimistic.push({
          id: event.assistantMessageId,
          branchId: event.branchId ?? '',
          parentMessageId: event.userMessageId ?? null,
          role: 'ASSISTANT',
          content: '',
          status: 'RUNNING',
          createdAt: now,
          sources: [],
        });
      }
      messages.value = optimistic.map((item) =>
        item.id === event.assistantMessageId ? { ...item, status: 'RUNNING' } : item,
      );
      void loadConversations();
    },
    onDelta(event: AiEvent) {
      if (!isCurrentStream()) return;
      if (!event.messageId) return;
      messages.value = messages.value.map((item) =>
        item.id === event.messageId
          ? { ...item, content: item.content + (event.text ?? '') }
          : item,
      );
    },
    onSources(event: AiEvent) {
      if (!isCurrentStream()) return;
      const warning = event.warning ? `提示：${event.warning}` : '';
      const sourceCount = Array.isArray(event.data) ? event.data.length : 0;
      const mode = sourceModeLabel(event.mode);
      sourceText.value = [mode, sourceCount ? `${sourceCount} 条来源` : '', warning]
        .filter(Boolean)
        .join(' · ');
    },
    onDone(event: AiEvent) {
      if (!isCurrentStream()) return;
      if (event.evidenceStatus === 'SUPPORTED') {
        sourceText.value = `${sourceText.value} · 结构化判定：有资料支持`;
      } else if (event.evidenceStatus === 'INSUFFICIENT') {
        sourceText.value = `${sourceText.value} · 结构化判定：资料不足`;
      }
      busy.value = false;
      activeMessageId.value = null;
      streamController.value = null;
      void loadConversations();
      void loadBranchesIfSelected();
    },
    onError(event: AiEvent) {
      if (!isCurrentStream()) return;
      busy.value = false;
      activeMessageId.value = null;
      streamController.value = null;
      message.error(event.message ?? 'AI 请求失败');
      void loadBranchesIfSelected();
    },
  };
}

async function loadBranchesIfSelected() {
  if (currentConversationId.value) {
    await loadBranches(currentConversationId.value, currentBranchId.value);
  }
}

async function runStream(
  start: (handlers: ReturnType<typeof streamHandlers>) => {
    controller: AbortController;
    done: Promise<void>;
  },
) {
  if (busy.value) return;
  const sequence = ++streamSequence;
  activeStreamSequence = sequence;
  busy.value = true;
  const stream = start(streamHandlers(sequence));
  streamController.value = stream.controller;
  await stream.done;
}

async function sendPrompt() {
  const text = prompt.value.trim();
  if (!text || busy.value) return;
  prompt.value = '';
  sourceText.value = '正在检索知识库…';
  await runStream((handlers) =>
    sendAiMessageApi(
      {
        conversationId: currentConversationId.value,
        branchId: currentBranchId.value,
        prompt: text,
      },
      handlers,
    ),
  );
}

function stopGeneration(messageId?: string) {
  const id = messageId ?? activeMessageId.value;
  // Invalidate pending SSE callbacks, abort the active HTTP request, and release the UI
  // synchronously. This also works during the short handshake before the message ID arrives.
  activeStreamSequence = ++streamSequence;
  streamController.value?.abort();
  streamController.value = null;
  activeMessageId.value = null;
  busy.value = false;
  sourceText.value = '生成已停止';
  if (!id) return;
  messages.value = messages.value.map((item) =>
    item.id === id ? { ...item, status: 'STOPPED' } : item,
  );
  // One non-blocking control request asks Spring Cloud/Dify to stop upstream generation.
  // No polling, loading state, timeout notice, or retry button is shown in the UI.
  void stopAiMessageApi(id)
    .then(({ stopped }) => {
      if (!stopped) return loadBranchesIfSelected();
    })
    .catch((error: unknown) => {
      console.warn('The stop signal could not be delivered to the backend.', error);
    });
}

async function continueAnswer(item: AiMessage) {
  if (busy.value) return;
  sourceText.value = '继续生成中…';
  await runStream((handlers) => continueAiMessageApi(item.id, handlers));
}

function beginEdit(item: AiMessage) {
  if (busy.value) return;
  editMessageId.value = item.id;
  editDraft.value = item.content;
}

async function saveEdit() {
  if (busy.value) return;
  const id = editMessageId.value;
  const text = editDraft.value.trim();
  if (!id || !text) return;
  editMessageId.value = null;
  sourceText.value = '创建新分支并生成中…';
  await runStream((handlers) => editAiMessageApi(id, text, handlers));
}

onMounted(() => {
  void loadConversations().catch(() =>
    message.error('读取 AI 会话失败，请确认 Gateway 与 ai-service 已启动。'),
  );
});
</script>

<template>
  <main
    class="grid min-h-[calc(100vh-7rem)] gap-4 p-3 text-foreground xl:grid-cols-[280px_minmax(0,1fr)]"
  >
    <aside
      class="flex min-h-52 flex-col rounded-2xl border border-border bg-muted/20 p-3 text-card-foreground"
    >
      <div class="flex items-center gap-2 px-2 py-3">
        <div
          class="grid size-9 place-items-center rounded-xl bg-primary text-sm font-bold text-primary-foreground"
        >
          JJ
        </div>
        <div>
          <p class="font-semibold">JJ Lin AI</p>
          <p class="text-xs text-muted-foreground">音乐知识助手</p>
        </div>
      </div>
      <Button class="mt-2" block :disabled="busy" @click="newConversation">＋ 新建对话</Button>
      <div class="mt-5 px-2 text-xs font-medium text-muted-foreground">最近对话</div>
      <div class="mt-2 flex-1 space-y-1 overflow-y-auto">
        <button
          v-for="item in conversations"
          :key="item.id"
          type="button"
          class="w-full rounded-xl px-3 py-2.5 text-left text-sm transition-colors"
          :class="
            currentConversationId === item.id
              ? 'bg-accent text-accent-foreground'
              : 'text-muted-foreground hover:bg-accent/60 hover:text-foreground'
          "
          :disabled="busy"
          @click="selectConversation(item)"
        >
          <span class="block truncate font-medium">{{ item.title }}</span>
          <span class="mt-1 block text-xs opacity-70">{{
            new Date(item.updatedAt).toLocaleDateString()
          }}</span>
        </button>
        <p v-if="!conversations.length" class="px-3 py-4 text-xs text-muted-foreground">
          对话记录会显示在这里
        </p>
      </div>
      <p class="px-2 pt-3 text-xs leading-5 text-muted-foreground">
        优先检索 JJLIN 知识库；没有可靠资料时再联网搜索。
      </p>
    </aside>

    <section
      class="flex min-h-[75vh] min-w-0 flex-col overflow-hidden rounded-2xl border border-border bg-card text-card-foreground"
    >
      <header
        class="flex min-h-16 items-center justify-between gap-3 border-b border-border px-5 py-3"
      >
        <div>
          <h1 class="font-semibold">
            {{
              currentConversationId
                ? conversations.find((item) => item.id === currentConversationId)?.title || '新对话'
                : '新对话'
            }}
          </h1>
          <p class="text-xs text-muted-foreground">AI 生成内容请结合引用来源核验</p>
        </div>
        <Select
          v-if="branches.length"
          :value="currentBranchId ?? undefined"
          class="min-w-40"
          :disabled="busy"
          :options="branches.map((branch) => ({ label: branch.name, value: branch.id }))"
          @change="handleBranchChange"
        />
      </header>

      <div class="flex-1 overflow-y-auto px-4 py-6 sm:px-8">
        <div
          v-if="!messages.length"
          class="mx-auto flex min-h-[48vh] max-w-3xl flex-col justify-center"
        >
          <div class="mb-8 text-center">
            <div
              class="mx-auto mb-5 grid size-14 place-items-center rounded-2xl bg-primary/10 text-xl font-bold text-primary"
            >
              JJ
            </div>
            <h2 class="text-2xl font-semibold tracking-tight sm:text-3xl">今天想了解哪首歌？</h2>
            <p class="mt-3 text-sm text-muted-foreground">可以问专辑发行时间、创作背景或合作作品</p>
          </div>
          <div class="grid gap-3 sm:grid-cols-2">
            <button
              v-for="example in [
                '《江南》收录在哪张专辑，什么时候发行？',
                '林俊杰和五月天合作过哪些歌曲？',
                '《黑暗骑士》为什么被称为暗黑三部曲之一？',
                '林俊杰与哪些海外音乐人合作过？',
              ]"
              :key="example"
              class="rounded-2xl border border-border bg-background p-4 text-left text-sm transition hover:border-primary/50 hover:bg-accent/40"
              :disabled="busy"
              @click="prompt = example"
            >
              <span class="block font-medium">{{ example }}</span
              ><span class="mt-2 block text-xs text-muted-foreground">点击后可编辑问题</span>
            </button>
          </div>
        </div>

        <div v-else class="mx-auto max-w-3xl space-y-8">
          <article v-for="item in messages" :key="item.id" class="group">
            <div
              v-if="item.role === 'USER'"
              class="ml-auto max-w-[90%] rounded-3xl bg-muted/60 px-5 py-3.5 sm:max-w-[78%]"
            >
              <template v-if="editMessageId === item.id">
                <Textarea v-model:value="editDraft" :rows="3" />
                <div class="mt-2 flex justify-end gap-2">
                  <Button type="primary" size="small" :disabled="busy" @click="saveEdit"
                    >编辑并生成新分支</Button
                  ><Button size="small" @click="editMessageId = null">取消</Button>
                </div>
              </template>
              <p v-else class="whitespace-pre-wrap break-words leading-7">{{ item.content }}</p>
              <div
                v-if="item.status === 'DONE' && editMessageId !== item.id"
                class="mt-2 flex justify-end opacity-0 transition group-hover:opacity-100"
              >
                <Button type="link" size="small" :disabled="busy" @click="beginEdit(item)"
                  >编辑问题</Button
                >
              </div>
            </div>
            <div v-else class="flex gap-3">
              <div
                class="grid size-8 shrink-0 place-items-center rounded-full bg-primary/10 text-xs font-bold text-primary"
              >
                AI
              </div>
              <div class="min-w-0 flex-1 pt-1">
                <div class="mb-2 flex items-center gap-2">
                  <strong class="text-sm">JJ Lin AI</strong
                  ><span class="text-xs text-muted-foreground">{{
                    messageStatusLabel(item.status)
                  }}</span>
                </div>
                <p class="whitespace-pre-wrap break-words leading-7">
                  {{ item.content || (item.status === 'RUNNING' ? '正在生成…' : '') }}
                </p>
                <div v-if="item.sources?.length" class="mt-4 rounded-xl bg-muted/30 p-3">
                  <p class="mb-2 text-xs font-medium text-muted-foreground">参考来源</p>
                  <ul class="space-y-1.5">
                    <li
                      v-for="(source, index) in item.sources"
                      :key="`${source.url}-${index}`"
                      class="flex flex-wrap items-center gap-x-2 text-xs"
                    >
                      <a
                        v-if="isHttpSourceUrl(source.url)"
                        :href="source.url"
                        target="_blank"
                        rel="noreferrer"
                        class="text-primary underline underline-offset-2"
                        >{{ source.title || source.url }}</a
                      >
                      <span v-else>{{ source.title || source.url }}</span
                      ><span class="text-muted-foreground"
                        >相关度 {{ source.score.toFixed(2) }}</span
                      >
                    </li>
                  </ul>
                </div>
                <Button
                  v-if="item.status === 'STOPPED'"
                  class="mt-3"
                  size="small"
                  @click="continueAnswer(item)"
                  >继续生成</Button
                >
              </div>
            </div>
          </article>
        </div>
      </div>

      <div class="bg-gradient-to-t from-card via-card to-transparent px-4 pb-3 pt-2 sm:px-8">
        <div
          class="mx-auto max-w-3xl rounded-3xl border border-border bg-background p-3 shadow-sm focus-within:border-primary/50"
        >
          <Textarea
            v-model:value="prompt"
            :auto-size="{ minRows: 2, maxRows: 6 }"
            :disabled="busy"
            :bordered="false"
            placeholder="向 JJ Lin AI 提问…"
            @keydown.enter.exact.prevent="sendPrompt"
          />
          <div class="mt-2 flex items-center justify-between gap-3">
            <span class="truncate pl-2 text-xs text-muted-foreground">{{ sourceText }}</span>
            <div class="flex shrink-0 gap-2">
              <Button v-if="canStop" danger shape="round" @click="() => stopGeneration()">停止</Button
              ><Button
                type="primary"
                shape="round"
                :disabled="busy || !prompt.trim()"
                @click="sendPrompt"
                >发送</Button
              >
            </div>
          </div>
        </div>
        <p class="mt-2 text-center text-[11px] text-muted-foreground">
          Enter 发送 · Shift + Enter 换行 · 回答由 AI 生成，请查看引用来源
        </p>
      </div>
    </section>

    <section class="xl:col-span-2">
      <details class="rounded-2xl border border-border bg-card p-4 text-card-foreground">
        <summary class="cursor-pointer font-semibold">后端实现：RAG 调用链与可运行源码</summary>
        <div class="mt-4 space-y-3">
          <p class="text-sm leading-6 text-muted-foreground">
            Controller 做参数校验；Service 持久化会话/分支，限制历史窗口并代理 Dify
            SSE；RagContextService 先查 Dify 数据集，未命中时才调用 Tavily。密钥只在后端环境变量中。
          </p>
          <div class="rounded-xl border border-border bg-muted/20 p-4">
            <h3 class="font-medium">一次提问的真实执行流程</h3>
            <p class="mt-1 text-xs text-muted-foreground">
              检索与联网兜底由 Spring 后端执行；Dify Chatflow 负责模型生成。
            </p>
            <ol class="mt-4 grid gap-3 text-sm md:grid-cols-3 xl:grid-cols-6">
              <li class="rounded-lg border border-border bg-card p-3">
                <span class="block text-xs text-muted-foreground">01 · 用户</span>提交问题
              </li>
              <li class="rounded-lg border border-border bg-card p-3">
                <span class="block text-xs text-muted-foreground">02 · Gateway</span>JWT
                校验并路由到 ai-service
              </li>
              <li class="rounded-lg border border-border bg-card p-3">
                <span class="block text-xs text-muted-foreground">03 · Spring</span
                >装配最近会话上下文
              </li>
              <li class="rounded-lg border border-border bg-card p-3">
                <span class="block text-xs text-muted-foreground">04 · Dify Knowledge</span>检索
                JJLIN 数据集
              </li>
              <li class="rounded-lg border border-border bg-card p-3">
                <span class="block text-xs text-muted-foreground">05 · 条件分支</span>未命中才请求
                Tavily
              </li>
              <li class="rounded-lg border border-border bg-card p-3">
                <span class="block text-xs text-muted-foreground">06 · Dify Chatflow</span>LLM
                流式生成并返回来源
              </li>
            </ol>
          </div>
          <details class="rounded-lg border border-border p-3">
            <summary class="cursor-pointer font-medium">
              展开：AiChatController.java（真实路径）
            </summary>
            <pre class="mt-3 overflow-x-auto rounded bg-muted p-3 text-xs">
@PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public SseEmitter stream(Principal principal, @Valid @RequestBody ChatSendDto request) {
  SseEmitter emitter = new SseEmitter(0L); // 用户可通过 Stop 主动中断
  service.stream(principal.getName(), request, emitter);
  return emitter;
}</pre
            >
            <code class="mt-2 block text-xs text-muted-foreground"
              >backend/ai-service/src/main/java/com/learning/cloud/controller/AiChatController.java</code
            >
          </details>
          <details class="rounded-lg border border-border p-3">
            <summary class="cursor-pointer font-medium">
              展开：AiChatService.java（沿父链读取受限上下文）
            </summary>
            <pre class="mt-3 overflow-x-auto rounded bg-muted p-3 text-xs">
private List&lt;AiChatMessage&gt; previousContextMessages(AiChatMessage message, String branchId) {
  List&lt;AiChatMessage&gt; newestFirst = new ArrayList&lt;&gt;();
  String parentId = message.getParentMessageId();
  while (parentId != null &amp;&amp; newestFirst.size() &lt; contextMaxMessages) {
    AiChatMessage parent = messages.selectById(parentId);
    if (parent == null || !branchId.equals(parent.getBranchId())) break;
    if ("DONE".equals(parent.getStatus()) || "STOPPED".equals(parent.getStatus())) newestFirst.add(parent);
    parentId = parent.getParentMessageId();
  }
  Collections.reverse(newestFirst);
  return newestFirst;
}</pre
            >
            <code class="mt-2 block text-xs text-muted-foreground"
              >backend/ai-service/src/main/java/com/learning/cloud/service/AiChatService.java</code
            >
          </details>
          <details class="rounded-lg border border-border p-3">
            <summary class="cursor-pointer font-medium">
              展开：RagContextService.java（先知识库、后联网）
            </summary>
            <pre class="mt-3 overflow-x-auto rounded bg-muted p-3 text-xs">
List&lt;Source&gt; knowledge = retrieveKnowledge(question);
if (!knowledge.isEmpty()) return build("KNOWLEDGE_BASE", knowledge);
List&lt;Source&gt; web = retrieveWeb(question);
if (!web.isEmpty()) return build("WEB_SEARCH", web);
return new RagContext("NONE", missingSourceInstruction(), List.of(), warning);</pre
            >
            <code class="mt-2 block text-xs text-muted-foreground"
              >backend/ai-service/src/main/java/com/learning/cloud/service/RagContextService.java</code
            >
          </details>
          <p class="text-xs text-muted-foreground">
            DIFY_BASE_URL、DIFY_CHAT_API_KEY、DIFY_KNOWLEDGE_API_KEY、DIFY_DATASET_IDS；联网兜底还需
            TAVILY_API_KEY。
          </p>
        </div>
      </details>
    </section>
  </main>
</template>
