<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { LearningUser } from '#/api';

import { computed, onMounted, ref } from 'vue';

import { ProfileBaseSetting } from '@vben/common-ui';
import { useAccess } from '@vben/access';
import { useUserStore } from '@vben/stores';

import { message } from 'ant-design-vue';

import { getMyProfileApi, getUserInfoApi, updateMyProfileApi, uploadMyAvatarApi } from '#/api';

const profileBaseSettingRef = ref<{
  getFormApi: () => { setValues: (values: Partial<LearningUser>) => void };
} | null>(null);
const profile = ref<LearningUser | null>(null);
const userStore = useUserStore();
const access = useAccess();
const canUpdateProfile = computed(() => access.hasAccessByCodes(['profile:update:self']));
const canUploadAvatar = computed(() => access.hasAccessByCodes(['profile:avatar:self']));

const formSchema = computed((): VbenFormSchema[] => [
  { fieldName: 'username', component: 'Input', label: '用户名', componentProps: { disabled: true } },
  { fieldName: 'displayName', component: 'Input', label: '显示名称', componentProps: { disabled: !canUpdateProfile.value } },
  { fieldName: 'email', component: 'Input', label: '邮箱', componentProps: { disabled: !canUpdateProfile.value } },
  { fieldName: 'organizationName', component: 'Input', label: '组织', componentProps: { disabled: true } },
  { fieldName: 'departmentName', component: 'Input', label: '部门', componentProps: { disabled: true } },
]);

async function loadProfile() {
  const data = await getMyProfileApi();
  profile.value = data;
  profileBaseSettingRef.value?.getFormApi().setValues(data);
}

async function handleSubmit(values: Record<string, unknown>) {
  try {
    const updated = await updateMyProfileApi({
      displayName: String(values.displayName ?? ''),
      email: String(values.email ?? ''),
    });
    profile.value = updated;
    profileBaseSettingRef.value?.getFormApi().setValues(updated);
    userStore.setUserInfo(await getUserInfoApi());
    message.success('个人资料已保存');
  } catch {
    // 请求拦截器负责显示服务端错误信息。
  }
}

async function handleAvatarUpload(event: Event) {
  const input = event.target;
  if (!(input instanceof HTMLInputElement)) return;
  const file = input.files?.[0];
  input.value = '';
  if (!file || !profile.value) return;
  try {
    const result = await uploadMyAvatarApi(file);
    profile.value.avatar = result.url;
    userStore.setUserInfo(await getUserInfoApi());
    message.success('头像已更新');
  } catch {
    // 请求拦截器负责显示服务端错误信息。
  }
}

onMounted(() => {
  void loadProfile().catch(() => {});
});
</script>

<template>
  <section class="max-w-3xl space-y-6">
    <div class="flex items-center gap-4 rounded-lg border border-border bg-card p-5 text-card-foreground">
      <img
        v-if="profile?.avatar"
        :src="profile.avatar"
        alt="个人头像"
        class="size-20 rounded-full border border-border object-cover"
      />
      <div v-else class="flex size-20 items-center justify-center rounded-full bg-muted text-2xl text-muted-foreground">
        {{ profile?.displayName?.slice(0, 1) || profile?.username?.slice(0, 1) || '?' }}
      </div>
      <div>
        <p class="font-medium">{{ profile?.displayName || profile?.username || '个人头像' }}</p>
        <label
          v-if="canUploadAvatar"
          class="mt-2 inline-flex cursor-pointer rounded-md border border-border bg-background px-3 py-1.5 text-sm hover:bg-accent"
        >
          更换头像
          <input
            class="sr-only"
            type="file"
            accept="image/png,image/jpeg,image/webp,image/gif"
            @change="handleAvatarUpload"
          />
        </label>
      </div>
    </div>
    <ProfileBaseSetting
      ref="profileBaseSettingRef"
      :form-schema="formSchema"
      @submit="handleSubmit"
    />
  </section>
</template>
