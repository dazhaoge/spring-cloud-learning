import { afterEach, describe, expect, it, vi } from 'vitest';

import { sendAiMessageApi } from './ai';
import type { AiStreamHandlers } from './ai';

vi.mock('@vben/stores', () => ({
  useAccessStore: () => ({ accessToken: 'test-access-token' }),
}));

vi.mock('#/api/request', () => ({ requestClient: {} }));

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('ai stream cancellation', () => {
  it('aborts the active fetch and treats cancellation as a normal stop', async () => {
    const fetchMock = vi.fn<typeof fetch>((_input, init) => new Promise<Response>((_resolve, reject) => {
      init?.signal?.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')));
    }));
    vi.stubGlobal('fetch', fetchMock);

    const handlers: AiStreamHandlers = {
      onStart: vi.fn(),
      onDelta: vi.fn(),
      onSources: vi.fn(),
      onDone: vi.fn(),
      onError: vi.fn(),
    };
    const stream = sendAiMessageApi({ conversationId: null, branchId: null, prompt: 'test' }, handlers);

    expect(fetchMock).toHaveBeenCalledOnce();
    expect(fetchMock.mock.calls[0]?.[1]?.signal).toBe(stream.controller.signal);

    stream.controller.abort();
    await stream.done;

    expect(handlers.onError).not.toHaveBeenCalled();
    expect(fetchMock).toHaveBeenCalledOnce();
  });
});
