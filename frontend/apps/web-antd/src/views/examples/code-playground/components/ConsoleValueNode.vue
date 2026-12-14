<script setup lang="ts">
import { computed, ref } from 'vue';

import type { ConsoleValueNode as ConsoleValue } from '../code-sandbox';

defineOptions({ name: 'ConsoleValueNode' });

const props = defineProps<{
  node: ConsoleValue;
}>();

const expanded = ref(false);
const hasChildren = computed(() => (props.node.children?.length ?? 0) > 0);
const displayPreview = computed(() => {
  if (!expanded.value) return props.node.preview;
  if (props.node.type === 'array') return '[';
  if (props.node.type === 'object' || props.node.type === 'error') return '{';
  return props.node.preview;
});
const valueClass = computed(() => {
  const styles: Record<ConsoleValue['type'], string> = {
    array: 'text-foreground',
    boolean: 'text-violet-600 dark:text-violet-400',
    error: 'text-red-600 dark:text-red-400',
    function: 'text-amber-700 dark:text-amber-400',
    null: 'text-muted-foreground',
    number: 'text-sky-700 dark:text-sky-400',
    object: 'text-foreground',
    reference: 'text-muted-foreground italic',
    string: 'text-emerald-700 dark:text-emerald-400',
    symbol: 'text-amber-700 dark:text-amber-400',
    undefined: 'text-muted-foreground italic',
  };
  return styles[props.node.type];
});
</script>

<template>
  <span class="inline-flex min-w-0 flex-wrap items-start gap-x-1">
    <button
      v-if="hasChildren"
      type="button"
      class="inline-flex h-5 w-4 shrink-0 items-center justify-center rounded text-muted-foreground hover:bg-accent hover:text-foreground"
      :aria-expanded="expanded"
      :aria-label="expanded ? '收起对象' : '展开对象'"
      @click="expanded = !expanded"
    >
      <span class="transition-transform" :class="expanded ? 'rotate-90' : ''">▸</span>
    </button>
    <span v-else class="inline-block w-4 shrink-0" />
    <span class="break-all" :class="valueClass">{{ displayPreview }}</span>
    <span v-if="hasChildren && !expanded" class="text-muted-foreground">{{ node.type === 'array' ? '…' : '' }}</span>
    <span v-if="expanded" class="basis-full pl-5">
      <span
        v-for="child in node.children"
        :key="child.key"
        class="flex min-w-0 items-start gap-1 leading-5"
      >
        <span class="shrink-0 text-muted-foreground">{{ child.key }}:</span>
        <ConsoleValueNode :node="child.value" />
      </span>
      <span class="block text-muted-foreground">{{ node.type === 'array' ? ']' : '}' }}</span>
    </span>
  </span>
</template>
