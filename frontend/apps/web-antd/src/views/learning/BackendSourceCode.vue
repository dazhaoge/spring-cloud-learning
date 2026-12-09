<script setup lang="ts">
import { computed, shallowRef } from 'vue';
import { Collapse, CollapsePanel, message } from 'ant-design-vue';

import { backendSourceCode } from './backend-source-examples';

const props = defineProps<{
  files: string[];
}>();

const expandedPaths = shallowRef<string[]>([]);

function getLanguage(path: string) {
  if (path.endsWith('.dockerignore')) return 'Docker';
  if (path.includes('.env.')) return 'dotenv';
  if (path.endsWith('.java')) return 'Java';
  if (path.endsWith('.yml') || path.endsWith('.yaml')) return 'YAML';
  if (path.endsWith('.sql')) return 'SQL';
  if (path.endsWith('.conf.template')) return 'Nginx';
  if (path.endsWith('Dockerfile')) return 'Dockerfile';
  if (path.endsWith('.md')) return 'Markdown';
  return 'Vue / TypeScript';
}

const examples = computed(() =>
  props.files.map((path) => ({
    path,
    code: backendSourceCode[path],
    language: getLanguage(path),
  })),
);

async function copySource(code: string | undefined) {
  if (!code) return;
  try {
    await navigator.clipboard.writeText(code);
    message.success('源码已复制');
  } catch {
    message.error('复制失败，请直接从源码文件复制');
  }
}
</script>

<template>
  <div>
    <p class="mb-3 text-sm text-muted-foreground">
      以下代码直接从仓库源码导入，展示完整文件。展开标题中的路径，可与 IDEA 中的原文件逐行对照。
    </p>
    <Collapse v-model:active-key="expandedPaths" ghost class="source-collapse">
      <CollapsePanel v-for="example in examples" :key="example.path">
        <template #header>
          <div class="flex min-w-0 flex-col gap-1 py-1 sm:flex-row sm:items-center sm:gap-3">
            <span class="shrink-0 rounded bg-muted px-2 py-0.5 text-xs text-muted-foreground">{{
              example.language
            }}</span>
            <code class="break-all text-xs text-foreground">{{ example.path }}</code>
          </div>
        </template>
        <div
          v-if="example.code"
          class="overflow-hidden rounded-lg border border-border bg-muted/50"
        >
          <div
            class="flex items-center justify-between border-b border-border px-3 py-2 text-xs text-muted-foreground"
          >
            <span>真实源码 · {{ example.language }}</span>
            <button
              type="button"
              class="rounded px-2 py-1 hover:bg-background hover:text-foreground"
              @click.stop="copySource(example.code)"
            >
              复制代码
            </button>
          </div>
          <pre
            class="max-h-[680px] overflow-auto p-4 text-xs leading-6 text-foreground"
          ><code>{{ example.code }}</code></pre>
        </div>
        <p
          v-else
          class="rounded-md border border-amber-500/30 bg-amber-500/5 p-3 text-sm text-amber-700 dark:text-amber-300"
        >
          找不到该源码文件。请核对仓库路径：{{ example.path }}
        </p>
      </CollapsePanel>
    </Collapse>
  </div>
</template>

<style scoped>
.source-collapse :deep(.ant-collapse-item) {
  border-bottom-color: hsl(var(--border));
}

.source-collapse :deep(.ant-collapse-header) {
  align-items: center;
  border-radius: 0.5rem;
}

.source-collapse :deep(.ant-collapse-header:hover) {
  background: hsl(var(--muted) / 0.55);
}

.source-collapse :deep(.ant-collapse-content-box) {
  padding: 0.25rem 0 1rem;
}
</style>
