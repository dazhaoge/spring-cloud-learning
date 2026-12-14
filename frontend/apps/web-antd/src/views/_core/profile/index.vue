<script setup lang="ts">
import { ref } from 'vue';

import { Profile } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import ProfileBase from './base-setting.vue';

const userStore = useUserStore();

const tabs = [
  {
    label: '个人资料',
    value: 'basic',
  },
];
const tabsValue = ref<string>('basic');
</script>
<template>
  <Profile
    v-model:model-value="tabsValue"
    title="个人中心"
    :user-info="userStore.userInfo"
    :tabs="tabs"
  >
    <template #content>
      <ProfileBase v-if="tabsValue === 'basic'" />
    </template>
  </Profile>
</template>
