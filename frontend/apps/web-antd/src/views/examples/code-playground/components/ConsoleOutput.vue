<script setup lang="ts">
import type { ConsoleEntry, ConsoleValueNode } from '../code-sandbox';

import ConsoleValueNodeView from './ConsoleValueNode.vue';

defineProps<{
  entries: ConsoleEntry[];
  returnValue?: ConsoleValueNode;
}>();

const levelGlyph: Record<ConsoleEntry['level'], string> = {
  debug: '·',
  error: '×',
  info: 'ℹ',
  log: '›',
  warn: '⚠',
};

const levelClass: Record<ConsoleEntry['level'], string> = {
  debug: 'text-muted-foreground',
  error: 'text-red-600 dark:text-red-400',
  info: 'text-sky-700 dark:text-sky-400',
  log: 'text-muted-foreground',
  warn: 'text-amber-700 dark:text-amber-400',
};
</script>

<template>
  <div class="max-h-96 min-h-28 overflow-auto rounded-lg bg-muted/70 p-3 font-mono text-xs leading-6 text-foreground">
    <div v-if="entries.length === 0 && !returnValue" class="py-2 text-muted-foreground">
      运行代码后，console 输出和返回值会显示在这里。
    </div>
    <div
      v-for="(entry, entryIndex) in entries"
      :key="entryIndex"
      class="flex min-w-0 items-start gap-2 border-b border-border/60 py-1 last:border-0"
    >
      <span class="w-4 shrink-0 text-center font-semibold" :class="levelClass[entry.level]">
        {{ levelGlyph[entry.level] }}
      </span>
      <div class="flex min-w-0 flex-wrap items-start gap-x-2 gap-y-1">
        <ConsoleValueNodeView
          v-for="(value, valueIndex) in entry.values"
          :key="valueIndex"
          :node="value"
        />
      </div>
    </div>
    <div v-if="returnValue" class="flex min-w-0 items-start gap-2 border-t border-border/60 pt-2">
      <span class="w-4 shrink-0 text-center text-primary">↳</span>
      <div class="flex min-w-0 flex-wrap items-start gap-x-2">
        <span class="shrink-0 text-muted-foreground">返回值:</span>
        <ConsoleValueNodeView :node="returnValue" />
      </div>
    </div>
  </div>
</template>
