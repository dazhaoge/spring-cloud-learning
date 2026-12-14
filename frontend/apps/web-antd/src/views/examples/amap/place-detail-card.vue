<script setup lang="ts">
import type { PoiDetails } from './amap-sdk';

import { computed, shallowRef } from 'vue';

import { createIconifyIcon } from '@vben/icons';

import { Button } from 'ant-design-vue';

const props = defineProps<{
  address: string;
  details?: PoiDetails;
  pending: boolean;
  title?: string;
}>();
const emit = defineEmits<{
  close: [];
  hoverChange: [hovered: boolean];
  useAddress: [kind: 'end' | 'start'];
}>();
const CloseIcon = createIconifyIcon('lucide:x');
const PreviousIcon = createIconifyIcon('lucide:chevron-left');
const NextIcon = createIconifyIcon('lucide:chevron-right');
const photoIndex = shallowRef(0);
const failedPhotos = shallowRef(new Set<string>());
const photos = computed(
  () =>
    props.details?.photos?.filter(({ url }) => !failedPhotos.value.has(url)) ??
    [],
);
const activeIndex = computed(
  () => photoIndex.value % Math.max(photos.value.length, 1),
);
const activePhoto = computed(() => photos.value[activeIndex.value]);
const name = computed(() => props.details?.name || props.title || '选中地点');
const category = computed(() => {
  const type = props.details?.categories || props.details?.type;
  if (typeof type !== 'string') return '';
  return [
    ...new Set(
      type
        .split(';')
        .map((label) => label.trim())
        .filter(Boolean),
    ),
  ].join(' / ');
});
const fields = computed(() => {
  const details = props.details;
  return [
    { label: '地址', value: props.address || details?.address },
    { label: '分类', value: category.value },
    { label: '别名', value: details?.alias },
    { label: '所在区域', value: details?.area },
    { label: '今日营业', value: details?.todayHours },
    {
      label: '营业时间',
      value:
        details?.hours === details?.todayHours ? undefined : details?.hours,
    },
    { label: '联系电话', value: details?.tel },
    { label: '楼层', value: details?.floor },
    { label: '特色', value: details?.tag },
  ].filter(({ value }) => typeof value === 'string' && value.trim());
});

function changePhoto(direction: number) {
  photoIndex.value =
    (activeIndex.value + direction + photos.value.length) % photos.value.length;
}

function removeUnavailablePhoto(url: string) {
  failedPhotos.value = new Set([...failedPhotos.value, url]);
}
</script>

<template>
  <article
    aria-label="地点详情"
    tabindex="0"
    class="place-detail-card rounded-xl border border-border bg-popover text-popover-foreground shadow-xl"
    @click.stop
    @pointerenter="emit('hoverChange', true)"
    @pointerleave="emit('hoverChange', false)"
    @wheel.stop
  >
    <header class="flex items-start justify-between gap-3 px-3 py-2.5">
      <div class="min-w-0">
        <h2 class="break-words text-base font-semibold leading-tight">
          {{ name }}
        </h2>
        <div
          v-if="details?.rating || details?.cost"
          class="mt-1 flex flex-wrap gap-x-3 text-xs"
        >
          <span
            v-if="details.rating"
            class="font-medium text-amber-600 dark:text-amber-400"
            >{{ details.rating }} 分</span
          >
          <span v-if="details.cost" class="text-muted-foreground"
            >人均 ¥{{ details.cost }}</span
          >
        </div>
      </div>
      <Button
        type="text"
        size="small"
        aria-label="关闭地点详情"
        @click="emit('close')"
      >
        <template #icon><CloseIcon class="size-4" /></template>
      </Button>
    </header>

    <figure
      v-if="activePhoto"
      class="relative mx-3 overflow-hidden rounded-lg bg-muted"
    >
      <img
        :key="activePhoto.url"
        :src="activePhoto.url"
        :alt="activePhoto.title || `${name}的地点照片`"
        class="h-32 w-full object-cover"
        referrerpolicy="no-referrer"
        @error="removeUnavailablePhoto(activePhoto.url)"
      />
      <div
        v-if="photos.length > 1"
        class="absolute inset-x-2 bottom-2 flex items-center justify-between gap-2"
      >
        <Button
          shape="circle"
          size="small"
          aria-label="上一张照片"
          @click="changePhoto(-1)"
        >
          <template #icon><PreviousIcon class="size-4" /></template>
        </Button>
        <span class="rounded-full bg-black/65 px-2 py-0.5 text-xs text-white"
          >{{ activeIndex + 1 }} / {{ photos.length }}</span
        >
        <Button
          shape="circle"
          size="small"
          aria-label="下一张照片"
          @click="changePhoto(1)"
        >
          <template #icon><NextIcon class="size-4" /></template>
        </Button>
      </div>
    </figure>

    <div class="space-y-2 px-3 py-2.5 text-xs">
      <p v-if="pending" role="status" class="text-muted-foreground">
        正在加载地点详情…
      </p>
      <dl class="space-y-1.5">
        <div
          v-for="field in fields"
          :key="field.label"
          class="grid grid-cols-[4.25rem_minmax(0,1fr)] gap-2"
        >
          <dt class="text-muted-foreground">{{ field.label }}</dt>
          <dd class="break-words">{{ field.value }}</dd>
        </div>
      </dl>
      <div v-if="details?.children?.length" class="border-t border-border pt-2">
        <p class="mb-1 text-muted-foreground">内部地点</p>
        <ul class="list-disc space-y-1 pl-4">
          <li v-for="(child, index) in details.children" :key="index">
            {{ child }}
          </li>
        </ul>
      </div>
    </div>

    <footer class="flex flex-wrap gap-2 border-t border-border px-3 py-2.5">
      <Button size="small" @click="emit('useAddress', 'start')"
        >设为起点</Button
      >
      <Button size="small" @click="emit('useAddress', 'end')">设为终点</Button>
    </footer>
  </article>
</template>

<style scoped>
.place-detail-card {
  width: min(20rem, 100%);
  max-height: min(100%, 25rem);
  overflow-y: auto;
  overscroll-behavior: contain;
  pointer-events: auto;
}
</style>
