import { useAccessStore } from '@vben/stores';

import { requestClient } from '#/api/request';

export interface AiConversation {
  id: string;
  title: string;
  activeBranchId: string | null;
  updatedAt: string;
}

export interface AiBranch {
  id: string;
  name: string;
  createdAt: string;
  forkedFromMessageId: string;
}

export interface AiMessage {
  id: string;
  branchId: string;
  parentMessageId: string | null;
  role: 'USER' | 'ASSISTANT';
  content: string;
  status: 'RUNNING' | 'STOPPING' | 'DONE' | 'STOPPED' | 'FAILED';
  createdAt: string;
  sources?: AiSource[];
}

export interface AiSource {
  title: string;
  content: string;
  url: string;
  score: number;
}

export interface AiConversationList {
  items: AiConversation[];
}

export interface AiEvent {
  conversationId?: string;
  branchId?: string;
  assistantMessageId?: string;
  userMessageId?: string;
  prompt?: string;
  messageId?: string;
  text?: string;
  message?: string;
  status?: AiMessage['status'];
  data?: unknown;
  mode?: 'KNOWLEDGE_BASE' | 'WEB_SEARCH' | 'NONE';
  warning?: string;
  evidenceStatus?: 'SUPPORTED' | 'INSUFFICIENT';
}

export interface AiStreamHandlers {
  onStart: (event: AiEvent) => void;
  onDelta: (event: AiEvent) => void;
  onSources: (event: AiEvent) => void;
  onDone: (event: AiEvent) => void;
  onError: (event: AiEvent) => void;
}

interface AiStreamPayload {
  conversationId: null | string;
  branchId: null | string;
  prompt: string;
}

export function getAiConversationsApi() {
  return requestClient.get<AiConversation[]>('/ai/conversations');
}

export function getAiBranchesApi(conversationId: string) {
  return requestClient.get<AiBranch[]>(`/ai/conversations/${conversationId}/branches`);
}

export function getAiMessagesApi(conversationId: string, branchId: string) {
  return requestClient.get<AiMessage[]>(`/ai/conversations/${conversationId}/messages`, {
    params: { branchId },
  });
}

export function stopAiMessageApi(messageId: string) {
  const accessStore = useAccessStore();
  const apiBase = import.meta.env.VITE_GLOB_API_URL || '/api';
  const endpoint = `${apiBase.replace(/\/$/, '')}/ai/chat/stop/${messageId}`;
  return fetch(endpoint, {
    method: 'POST',
    headers: accessStore.accessToken ? { Authorization: `Bearer ${accessStore.accessToken}` } : {},
  }).then(async (response) => {
    if (!response.ok) throw new Error(`Stop request failed: ${response.status}`);
    return response.json() as Promise<{ stopped: boolean }>;
  });
}

export function continueAiMessageApi(messageId: string, handlers: AiStreamHandlers) {
  return startStream(`/api/ai/chat/continue/${messageId}`, undefined, handlers);
}

export function sendAiMessageApi(payload: AiStreamPayload, handlers: AiStreamHandlers) {
  return startStream('/api/ai/chat/stream', payload, handlers);
}

export function editAiMessageApi(messageId: string, prompt: string, handlers: AiStreamHandlers) {
  return startStream(`/api/ai/chat/edit/${messageId}`, { prompt }, handlers);
}

function startStream(url: string, body: unknown, handlers: AiStreamHandlers) {
  const controller = new AbortController();
  const accessStore = useAccessStore();
  const apiBase = import.meta.env.VITE_GLOB_API_URL || '/api';
  const endpoint = `${apiBase.replace(/\/$/, '')}${url.replace(/^\/api/, '')}`;
  const done = consumeStream(endpoint, body, accessStore.accessToken, controller.signal, handlers);
  return { controller, done };
}

async function consumeStream(
  url: string,
  body: unknown,
  token: null | string,
  signal: AbortSignal,
  handlers: AiStreamHandlers,
) {
  try {
    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    });
    if (!response.ok || !response.body) {
      const errorText = await response.text();
      handlers.onError({ message: errorText || `AI 服务响应异常：${response.status}` });
      return;
    }

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    while (true) {
      const result = await reader.read();
      if (result.done) break;
      buffer += decoder.decode(result.value, { stream: true });
      const blocks = buffer.split(/\r?\n\r?\n/);
      buffer = blocks.pop() ?? '';
      for (const block of blocks) parseEventBlock(block, handlers);
    }
    buffer += decoder.decode();
    if (buffer.trim()) parseEventBlock(buffer, handlers);
  } catch (error) {
    if (signal.aborted) return;
    handlers.onError({ message: error instanceof Error ? error.message : String(error) });
  }
}

function parseEventBlock(block: string, handlers: AiStreamHandlers) {
  let eventName = '';
  let data = '';
  for (const line of block.split(/\r?\n/)) {
    if (line.startsWith('event:')) eventName = line.slice(6).trim();
    if (line.startsWith('data:')) data += line.slice(5).trim();
  }
  if (!data) return;
  let event: AiEvent;
  try {
    event = JSON.parse(data) as AiEvent;
  } catch {
    event = { message: data };
  }
  if (eventName === 'start') handlers.onStart(event);
  if (eventName === 'delta') handlers.onDelta(event);
  if (eventName === 'sources') handlers.onSources(event);
  if (eventName === 'done') handlers.onDone(event);
  if (eventName === 'error') handlers.onError(event);
}
