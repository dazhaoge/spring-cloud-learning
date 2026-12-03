<script setup lang="ts">
import { onMounted, ref } from 'vue';

import type { RbacOverview, RbacRole, RbacUser } from '#/api';
import { assignRolePermissionsApi, assignUserRolesApi, getRbacOverviewApi } from '#/api';

const data = ref<RbacOverview | null>(null);
const busyKey = ref('');
const notice = ref('');

async function load() {
  data.value = await getRbacOverviewApi();
}

async function saveUserRoles(user: RbacUser) {
  busyKey.value = `user-${user.id}`;
  try {
    await assignUserRolesApi(user.id, user.roleIds);
    notice.value = `已更新 ${user.username} 的角色`;
    await load();
  } finally {
    busyKey.value = '';
  }
}

async function saveRolePermissions(role: RbacRole) {
  busyKey.value = `role-${role.id}`;
  try {
    await assignRolePermissionsApi(role.id, role.permissionCodes);
    notice.value = `已更新 ${role.name} 的权限`;
    await load();
  } finally {
    busyKey.value = '';
  }
}

onMounted(load);
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header>
      <p class="text-sm text-primary">系统管理 · 仅管理员可见</p>
      <h1 class="mt-2 text-2xl font-semibold">RBAC 角色与权限管理</h1>
      <p class="mt-2 text-muted-foreground">将演示用户分配给角色，再给角色分配权限码。保存后，后端下一次请求会从 MySQL 重新加载权限。</p>
    </header>

    <p v-if="notice" class="rounded-md border border-border bg-card p-3 text-sm text-foreground">{{ notice }}</p>

    <section class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="mb-4 font-semibold">用户角色分配</h2>
      <div class="space-y-4">
        <article v-for="user in data?.users ?? []" :key="user.id" class="grid gap-3 rounded-md border border-border p-4 md:grid-cols-[minmax(0,1fr)_minmax(0,2fr)_auto] md:items-center">
          <div>
            <div class="font-medium">{{ user.displayName }}</div>
            <div class="text-sm text-muted-foreground">{{ user.username }}</div>
          </div>
          <select v-model="user.roleIds" multiple aria-label="选择用户角色" class="min-h-24 w-full rounded-md border border-input bg-background p-2 text-foreground">
            <option v-for="role in data?.roles ?? []" :key="role.id" :value="role.id">{{ role.name }} ({{ role.code }})</option>
          </select>
          <button class="rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="busyKey !== ''" @click="saveUserRoles(user)">{{ busyKey === `user-${user.id}` ? '保存中…' : '保存用户角色' }}</button>
        </article>
      </div>
      <p class="mt-3 text-xs text-muted-foreground">按住 Ctrl 可在多选框中选择多个角色。为了避免误操作，不能移除当前操作者自己的 ADMIN 角色。</p>
    </section>

    <section class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="mb-2 font-semibold">角色权限分配</h2>
      <p class="mb-4 text-sm text-muted-foreground">权限码也是前端按钮控制和后端 @PreAuthorize 校验使用的唯一标识。</p>
      <div class="space-y-5">
        <article v-for="role in data?.roles ?? []" :key="role.id" class="rounded-md border border-border p-4">
          <div class="mb-3">
            <h3 class="font-medium">{{ role.name }}</h3>
            <code class="text-xs text-muted-foreground">{{ role.code }}</code>
          </div>
          <div class="grid gap-4 lg:grid-cols-[minmax(0,1fr)_auto] lg:items-end">
            <select v-model="role.permissionCodes" multiple :aria-label="`${role.name} 权限`" class="min-h-48 w-full rounded-md border border-input bg-background p-2 text-foreground">
              <option v-for="permission in data?.permissions ?? []" :key="permission.code" :value="permission.code">{{ permission.resource }} · {{ permission.name }} ({{ permission.code }})</option>
            </select>
            <button class="rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="busyKey !== ''" @click="saveRolePermissions(role)">{{ busyKey === `role-${role.id}` ? '保存中…' : '保存角色权限' }}</button>
          </div>
        </article>
      </div>
    </section>

    <aside class="rounded-lg border border-border bg-muted p-4 text-sm text-foreground">
      <h2 class="font-semibold">对应后端接口</h2>
      <pre class="mt-2 overflow-x-auto text-muted-foreground"><code>GET /api/admin/rbac
PUT /api/admin/rbac/users/{userId}/roles
PUT /api/admin/rbac/roles/{roleId}/permissions
权限要求：rbac:manage</code></pre>
    </aside>
  </main>
</template>
