<script setup lang="ts">
import type { MapSdk, SearchTip } from './amap-sdk';

import { computed, onUnmounted, shallowRef, watch } from 'vue';

import { AutoComplete, Spin } from 'ant-design-vue';

const props = defineProps<{
  placeholder: string;
  sdk?: MapSdk;
  selected?: string;
}>();
const emit = defineEmits<{
  editing: [value: boolean];
  focus: [];
  picked: [tip: SearchTip];
  searchError: [error: unknown];
}>();

const text = shallowRef(props.selected ?? '');
const matches = shallowRef<SearchTip[]>([]);
const busy = shallowRef(false);
const expanded = shallowRef(false);
let timer: ReturnType<typeof setTimeout> | undefined;
let revision = 0;

const options = computed(() => {
  const candidates = new Map<string, SearchTip>();
  for (const tip of matches.value) {
    if (!tip.name) continue;
    const label = [tip.name, tip.district, tip.address]
      .filter(Boolean)
      .join(' · ');
    if (!candidates.has(label)) candidates.set(label, tip);
  }
  return [...candidates].map(([value, tip]) => ({ value, tip }));
});

function cancelSearch() {
  revision++;
  clearTimeout(timer);
  busy.value = false;
  matches.value = [];
}

function search(value: string) {
  cancelSearch();
  expanded.value = Boolean(value.trim());
  emit('editing', value !== (props.selected ?? ''));
  const sdk = props.sdk;
  const term = value.trim();
  if (!sdk || !term) return;
  const request = revision;
  busy.value = true;
  timer = setTimeout(async () => {
    try {
      const results = await sdk.suggestions(term);
      if (request === revision) matches.value = results;
    } catch (error) {
      if (request === revision) emit('searchError', error);
    } finally {
      if (request === revision) busy.value = false;
    }
  }, 300);
}

function select(value: unknown) {
  const option = options.value.find((candidate) => candidate.value === value);
  if (!option) return;
  expanded.value = false;
  cancelSearch();
  emit('picked', option.tip);
}

watch(
  () => props.selected,
  (value) => {
    cancelSearch();
    expanded.value = false;
    text.value = value ?? '';
  },
);
onUnmounted(cancelSearch);
</script>

<template>
  <AutoComplete
    v-model:value="text"
    :aria-label="placeholder"
    :placeholder="placeholder"
    :options="options"
    :open="expanded && options.length > 0"
    :disabled="!sdk"
    :filter-option="false"
    class="min-w-0 w-full"
    @focus="emit('focus')"
    @blur="expanded = false"
    @keydown.esc="expanded = false"
    @search="search"
    @select="select"
  >
    <template v-if="busy" #notFoundContent><Spin size="small" /></template>
  </AutoComplete>
</template>
