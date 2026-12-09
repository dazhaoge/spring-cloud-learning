<script setup lang="ts">
import { onMounted, ref } from 'vue';

import { useAccess } from '@vben/access';

import type { LearningUser } from '#/api';
import { getMyProfileApi, getUsersApi, updateMyProfileApi, uploadMyAvatarApi } from '#/api';

const profile = ref<LearningUser | null>(null);
const users = ref<LearningUser[]>([]);
const total = ref(0);
const saving = ref(false);
const notice = ref('');
const { hasAccessByCodes } = useAccess();
const canUpdateProfile = () => hasAccessByCodes(['profile:update:self']);
const canUploadAvatar = () => hasAccessByCodes(['profile:avatar:self']);

async function loadUsers() {
  const [me, page] = await Promise.all([getMyProfileApi(), getUsersApi(1, 10)]);
  profile.value = me;
  users.value = page.items;
  total.value = page.total;
}

async function saveProfile() {
  if (!profile.value || !canUpdateProfile()) return;
  saving.value = true;
  try {
    profile.value = await updateMyProfileApi({
      displayName: profile.value.displayName,
      email: profile.value.email,
    });
    notice.value = '个人资料已保存到 MySQL';
  } finally {
    saving.value = false;
  }
}

async function uploadAvatar(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (!file || !profile.value || !canUploadAvatar()) return;
  const uploaded = await uploadMyAvatarApi(file);
  profile.value.avatar = uploaded.url;
  notice.value = '头像上传成功并持久化到 Docker 数据卷';
  input.value = '';
}

onMounted(loadUsers);
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header>
      <h1 class="text-2xl font-semibold">用户与个人资料</h1>
      <p class="mt-2 text-muted-foreground">用户列表和个人资料由 Spring API 查询 MySQL；头像保存到 Compose 数据卷。</p>
    </header>

    <section v-if="profile" class="grid gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(0,1.2fr)]">
      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="mb-4 font-semibold">个人信息编辑</h2>
        <div class="mb-4 flex items-center gap-4">
          <img v-if="profile.avatar" :src="profile.avatar" alt="个人头像" class="h-20 w-20 rounded-full object-cover" />
          <div v-else class="flex h-20 w-20 items-center justify-center rounded-full bg-primary/10 text-xl text-primary">{{ profile.displayName.slice(0, 1) }}</div>
          <label v-if="canUploadAvatar()" class="cursor-pointer rounded-md border border-border bg-background px-3 py-2 text-sm text-foreground hover:bg-accent">上传头像<input class="sr-only" type="file" accept="image/png,image/jpeg,image/webp,image/gif" @change="uploadAvatar" /></label>
        </div>
        <label class="mb-3 block space-y-1 text-sm text-foreground">用户名<input :value="profile.username" disabled class="w-full rounded-md border border-input bg-muted px-3 py-2 text-muted-foreground" /></label>
        <label class="mb-3 block space-y-1 text-sm text-foreground">显示名称<input v-model="profile.displayName" :disabled="!canUpdateProfile()" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground disabled:bg-muted" /></label>
        <label class="mb-4 block space-y-1 text-sm text-foreground">邮箱<input v-model="profile.email" type="email" :disabled="!canUpdateProfile()" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground disabled:bg-muted" /></label>
        <div class="mb-4 grid gap-3 text-sm sm:grid-cols-2">
          <p class="text-muted-foreground">组织：<span class="text-foreground">{{ profile.organizationName || '未分配' }}</span></p>
          <p class="text-muted-foreground">部门：<span class="text-foreground">{{ profile.departmentName || '未分配' }}</span></p>
        </div>
        <button v-if="canUpdateProfile()" class="rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="saving" @click="saveProfile">{{ saving ? '保存中…' : '保存个人信息' }}</button>
        <p v-if="notice" class="mt-3 text-sm text-emerald-600 dark:text-emerald-400">{{ notice }}</p>
      </article>

      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <div class="mb-4 flex items-center justify-between"><h2 class="font-semibold text-foreground">用户列表</h2><span class="text-sm text-muted-foreground">共 {{ total }} 人</span></div>
        <div class="overflow-x-auto">
          <table class="w-full border-collapse text-left text-sm">
            <thead><tr class="border-b border-border text-muted-foreground"><th class="p-2">ID</th><th class="p-2">用户名</th><th class="p-2">显示名称</th><th class="p-2">组织</th><th class="p-2">部门</th><th class="p-2">邮箱</th></tr></thead>
            <tbody>
              <tr v-for="user in users" :key="user.id" class="border-b border-border last:border-0"><td class="p-2 text-foreground">{{ user.id }}</td><td class="p-2 text-foreground">{{ user.username }}</td><td class="p-2 text-foreground">{{ user.displayName }}</td><td class="p-2 text-foreground">{{ user.organizationName || '未分配' }}</td><td class="p-2 text-foreground">{{ user.departmentName || '未分配' }}</td><td class="p-2 text-foreground">{{ user.email }}</td></tr>
            </tbody>
          </table>
        </div>
      </article>
    </section>
  </main>
</template>
