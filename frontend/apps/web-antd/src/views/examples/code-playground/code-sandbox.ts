export interface ConsoleValueNode {
  type: 'array' | 'boolean' | 'error' | 'function' | 'null' | 'number' | 'object' | 'reference' | 'string' | 'symbol' | 'undefined';
  preview: string;
  children?: Array<{ key: string; value: ConsoleValueNode }>;
}

export interface ConsoleEntry {
  level: 'debug' | 'error' | 'info' | 'log' | 'warn';
  values: ConsoleValueNode[];
}

export interface CodeRunResult {
  status: 'success' | 'error' | 'timeout' | 'cancelled';
  logs: ConsoleEntry[];
  consoleErrors: ConsoleEntry[];
  returnValue?: ConsoleValueNode;
  error?: string;
  elapsedMs?: number;
}

interface ActiveCodeRun {
  promise: Promise<CodeRunResult>;
  cancel: () => void;
}

const CHANNEL = 'spring-cloud-learning-code-runner';
const TIMEOUT_MS = 3000;

// Worker isolates CPU-bound code; its iframe has a unique origin and a restrictive CSP.
const workerSource = `
const logs = [];
const consoleErrors = [];
const inspect = (value, ancestors = new WeakSet(), depth = 0) => {
  if (value === null) return { type: 'null', preview: 'null' };
  const kind = typeof value;
  if (kind === 'undefined') return { type: 'undefined', preview: 'undefined' };
  if (kind === 'string') return { type: 'string', preview: JSON.stringify(value) };
  if (kind === 'number' || kind === 'boolean') return { type: kind, preview: String(value) };
  if (kind === 'bigint') return { type: 'number', preview: String(value) + 'n' };
  if (kind === 'symbol') return { type: 'symbol', preview: String(value) };
  if (kind === 'function') return { type: 'function', preview: 'ƒ ' + (value.name || '(anonymous)') + '()' };
  if (ancestors.has(value)) return { type: 'reference', preview: '[Circular]' };
  if (depth >= 5) return { type: Array.isArray(value) ? 'array' : 'object', preview: Array.isArray(value) ? 'Array(…) […]' : '{…}' };

  ancestors.add(value);
  let type = Array.isArray(value) ? 'array' : 'object';
  let preview = Array.isArray(value) ? 'Array(' + value.length + ')' : '{…}';
  let keys = [];
  if (value instanceof Error) {
    type = 'error';
    preview = (value.name || 'Error') + ': ' + value.message;
    keys = ['name', 'message', 'stack', ...Object.keys(value)];
  } else if (value instanceof Date) {
    ancestors.delete(value);
    return { type: 'object', preview: Number.isNaN(value.getTime()) ? 'Invalid Date' : value.toISOString() };
  } else if (value instanceof RegExp) {
    ancestors.delete(value);
    return { type: 'object', preview: String(value) };
  } else if (value instanceof Map) {
    preview = 'Map(' + value.size + ')';
    keys = Array.from(value.entries(), (_entry, index) => String(index));
  } else if (value instanceof Set) {
    preview = 'Set(' + value.size + ')';
    keys = Array.from(value.values(), (_entry, index) => String(index));
  } else if (Array.isArray(value)) {
    keys = Array.from({ length: Math.min(value.length, 100) }, (_item, index) => String(index));
    if (value.length > keys.length) keys.push('… ' + (value.length - keys.length) + ' more');
  } else {
    keys = Object.keys(value).slice(0, 100);
    if (Object.keys(value).length > keys.length) keys.push('… more');
  }

  const children = keys.map((key) => {
    if (key.startsWith('…')) return { key, value: { type: 'undefined', preview: '' } };
    let item;
    try {
      if (value instanceof Map) item = Array.from(value.entries())[Number(key)];
      else if (value instanceof Set) item = Array.from(value.values())[Number(key)];
      else item = value[key];
    } catch (error) {
      item = error;
    }
    return { key, value: inspect(item, ancestors, depth + 1) };
  });
  ancestors.delete(value);
  return { type, preview, children };
};
const append = (level, target, values) => {
  if (target.length < 100) target.push({ level, values: values.map((value) => inspect(value)) });
};
const outputConsole = {
  log: (...values) => append('log', logs, values),
  info: (...values) => append('info', logs, values),
  warn: (...values) => append('warn', logs, values),
  debug: (...values) => append('debug', logs, values),
  error: (...values) => append('error', consoleErrors, values),
};
self.addEventListener('error', (event) => {
  append('error', consoleErrors, [event.error || event.message]);
});
self.addEventListener('unhandledrejection', (event) => {
  append('error', consoleErrors, [event.reason]);
});
self.onmessage = async ({ data: source }) => {
  try {
    const AsyncFunction = Object.getPrototypeOf(async function () {}).constructor;
    const run = new AsyncFunction('console', '"use strict";\\n' + source);
    const value = await run(outputConsole);
    await Promise.resolve();
    self.postMessage({ type: 'result', status: consoleErrors.length > 0 ? 'error' : 'success', logs, consoleErrors, returnValue: value === undefined ? undefined : inspect(value) });
  } catch (error) {
    const detail = error instanceof Error ? (error.stack || error.message) : String(error);
    self.postMessage({ type: 'result', status: 'error', logs, consoleErrors, error: detail });
  }
};
`;

const sandboxHtml = `<!doctype html>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline' 'unsafe-eval'; worker-src blob:; connect-src 'none'; img-src data:; style-src 'unsafe-inline'; object-src 'none'; base-uri 'none'; form-action 'none'">
<script>
const channel = ${JSON.stringify(CHANNEL)};
const workerSource = ${JSON.stringify(workerSource)};
let activeWorker;
window.addEventListener('message', (event) => {
  if (event.source !== parent || event.data?.channel !== channel) return;
  if (activeWorker) activeWorker.terminate();
  const blob = new Blob([workerSource], { type: 'text/javascript' });
  const url = URL.createObjectURL(blob);
  activeWorker = new Worker(url);
  activeWorker.onmessage = ({ data }) => parent.postMessage({ channel, ...data }, '*');
  activeWorker.onerror = (error) => parent.postMessage({ channel, type: 'result', status: 'error', logs: [], consoleErrors: [], error: error.message }, '*');
  activeWorker.postMessage(event.data.source);
});
</script>`;

function isConsoleValueNode(value: unknown): value is ConsoleValueNode {
  if (!value || typeof value !== 'object') return false;
  const node = value as Partial<ConsoleValueNode>;
  return typeof node.type === 'string' && typeof node.preview === 'string';
}

function isConsoleEntry(value: unknown): value is ConsoleEntry {
  if (!value || typeof value !== 'object') return false;
  const entry = value as Partial<ConsoleEntry>;
  return typeof entry.level === 'string'
    && Array.isArray(entry.values)
    && entry.values.every(isConsoleValueNode);
}

export function runCodeInSandbox(source: string): ActiveCodeRun {
  const frame = document.createElement('iframe');
  frame.title = '隔离代码执行环境';
  frame.setAttribute('sandbox', 'allow-scripts');
  frame.setAttribute('aria-hidden', 'true');
  frame.style.display = 'none';
  frame.srcdoc = sandboxHtml;

  const startedAt = performance.now();
  let timer: number | undefined;
  let settled = false;
  let resolveResult: (result: CodeRunResult) => void = () => {};

  const finish = (result: CodeRunResult) => {
    if (settled) return;
    settled = true;
    if (timer !== undefined) window.clearTimeout(timer);
    window.removeEventListener('message', onMessage);
    frame.remove();
    resolveResult({
      ...result,
      consoleErrors: result.consoleErrors ?? [],
      elapsedMs: Math.round(performance.now() - startedAt),
    });
  };

  const onMessage = (event: MessageEvent) => {
    if (event.source !== frame.contentWindow || event.data?.channel !== CHANNEL || event.data?.type !== 'result') {
      return;
    }
    finish({
      status: event.data.status,
      logs: Array.isArray(event.data.logs) ? event.data.logs.filter(isConsoleEntry) : [],
      consoleErrors: Array.isArray(event.data.consoleErrors)
        ? event.data.consoleErrors.filter(isConsoleEntry)
        : [],
      returnValue: isConsoleValueNode(event.data.returnValue) ? event.data.returnValue : undefined,
      error: typeof event.data.error === 'string' ? event.data.error : undefined,
    });
  };

  const promise = new Promise<CodeRunResult>((resolve) => {
    resolveResult = resolve;
  });
  window.addEventListener('message', onMessage);
  frame.addEventListener('load', () => {
    frame.contentWindow?.postMessage({ channel: CHANNEL, source }, '*');
  }, { once: true });
  document.body.append(frame);
  timer = window.setTimeout(() => finish({
    status: 'timeout',
    logs: [],
    consoleErrors: [],
    error: '运行超过 3 秒，已终止执行。',
  }), TIMEOUT_MS);

  return {
    promise,
    cancel: () => finish({ status: 'cancelled', logs: [], consoleErrors: [] }),
  };
}

/** Lightweight, local suggestions; user code is never uploaded to an AI provider. */
export function suggestCodeImprovements(source: string): string[] {
  const suggestions: string[] = [];
  if (/\bvar\s/.test(source)) suggestions.push('使用 const/let 替代 var，让变量作用域和可变性更明确。');
  if (/(^|[^=!])==(?!=)/m.test(source) || /!=(?!=)/.test(source)) {
    suggestions.push('将宽松比较改为 === 或 !==，避免隐式类型转换造成意外结果。');
  }
  if (/\.sort\(\s*\)/.test(source)) {
    suggestions.push('如果排序的是数字，请提供比较函数；默认 sort 会按字符串顺序比较。');
  }
  if (/JSON\.parse\s*\(/.test(source) && !/try\s*\{[\s\S]*JSON\.parse\s*\(/.test(source)) {
    suggestions.push('JSON.parse 可能抛出异常；处理外部数据时可使用 try/catch。');
  }
  if ((source.match(/\b(for|while)\s*\(/g) ?? []).length > 1) {
    suggestions.push('代码包含多个循环；如果循环彼此嵌套，检查时间复杂度，并评估使用 Map/Set 索引查找。');
  }
  if (suggestions.length === 0) {
    suggestions.push('未触发常见规则。可继续检查数据规模、时间复杂度、异常处理和边界条件。');
  }
  return suggestions;
}
