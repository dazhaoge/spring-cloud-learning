<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { DatePicker } from 'ant-design-vue';
import type { Dayjs } from 'dayjs';

import { useAccess } from '@vben/access';

import type { DemoForm } from '#/api';
import { createFormApi, deleteFormApi, getFormsApi, updateFormApi } from '#/api';

const RangePicker = DatePicker.RangePicker;

const rows = ref<DemoForm[]>([]);
const page = ref(1);
const size = ref(10);
const total = ref(0);
const keyword = ref('');
const createdAtRange = ref<[Dayjs, Dayjs]>();
const editingId = ref<number | null>(null);
const name = ref('');
const description = ref('');
const busy = ref(false);
const { hasAccessByCodes } = useAccess();
const canCreate = computed(() => hasAccessByCodes(['form:create']));
const canUpdate = computed(() => hasAccessByCodes(['form:update']));
const canDelete = computed(() => hasAccessByCodes(['form:delete']));
const canWrite = computed(() => canCreate.value || canUpdate.value);

async function loadPage() {
  const startDate = createdAtRange.value?.[0].format('YYYY-MM-DD');
  const endDate = createdAtRange.value?.[1].format('YYYY-MM-DD');
  const result = await getFormsApi(page.value, size.value, keyword.value, startDate, endDate);
  rows.value = result.items;
  total.value = result.total;
}

function resetForm() {
  editingId.value = null;
  name.value = '';
  description.value = '';
}

function editRow(row: DemoForm) {
  editingId.value = row.id;
  name.value = row.name;
  description.value = row.description ?? '';
}

async function saveForm() {
  if (!name.value.trim()) return;
  if (editingId.value === null ? !canCreate.value : !canUpdate.value) return;
  busy.value = true;
  try {
    const payload = { name: name.value.trim(), description: description.value.trim() };
    if (editingId.value === null) await createFormApi(payload);
    else await updateFormApi(editingId.value, payload);
    resetForm();
    await loadPage();
  } finally {
    busy.value = false;
  }
}

async function removeRow(id: number) {
  if (!canDelete.value) return;
  await deleteFormApi(id);
  await loadPage();
}

onMounted(loadPage);
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header>
      <h1 class="text-2xl font-semibold">表单分页 CRUD 示例</h1>
      <p class="mt-2 text-muted-foreground">后端使用权限码控制读写：管理员可以管理记录，普通用户只能查看；接口会独立校验权限。</p>
    </header>

    <section v-if="canWrite" class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="mb-4 font-semibold">{{ editingId === null ? '新增记录' : `编辑记录 #${editingId}` }}</h2>
      <div class="grid gap-3 md:grid-cols-2">
        <label class="space-y-1 text-sm text-foreground">名称
          <input v-model="name" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground placeholder:text-muted-foreground" maxlength="120" />
        </label>
        <label class="space-y-1 text-sm text-foreground">说明
          <input v-model="description" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground placeholder:text-muted-foreground" />
        </label>
      </div>
      <div class="mt-4 flex gap-2">
        <button class="rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="busy || !name.trim() || (editingId === null ? !canCreate : !canUpdate)" @click="saveForm">{{ busy ? '保存中…' : '保存' }}</button>
        <button v-if="editingId !== null" class="rounded-md border border-border bg-background px-4 py-2 text-foreground hover:bg-accent" @click="resetForm">取消编辑</button>
      </div>
    </section>

    <section class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
        <h2 class="font-semibold text-foreground">MySQL 记录（共 {{ total }} 条）</h2>
        <form class="flex flex-wrap gap-2" @submit.prevent="page = 1; loadPage()">
          <input v-model="keyword" class="rounded-md border border-input bg-background px-3 py-2 text-foreground placeholder:text-muted-foreground" placeholder="按名称搜索" />
          <RangePicker v-model:value="createdAtRange" format="YYYY-MM-DD" />
          <button class="rounded-md border border-border bg-background px-3 py-2 text-foreground hover:bg-accent">查询</button>
          <button type="button" class="rounded-md border border-border bg-background px-3 py-2 text-foreground hover:bg-accent" @click="keyword = ''; createdAtRange = undefined; page = 1; loadPage()">重置</button>
        </form>
      </div>
      <div class="overflow-x-auto">
        <table class="w-full border-collapse text-left text-sm">
          <thead><tr class="border-b border-border text-muted-foreground"><th class="p-2">ID</th><th class="p-2">名称</th><th class="p-2">说明</th><th class="p-2">创建时间</th><th class="p-2">操作</th></tr></thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id" class="border-b border-border last:border-0">
              <td class="p-2 text-foreground">{{ row.id }}</td><td class="p-2 text-foreground">{{ row.name }}</td><td class="p-2 text-foreground">{{ row.description }}</td><td class="p-2 text-foreground">{{ row.createdAt }}</td>
              <td class="space-x-3 p-2"><button v-if="canUpdate" class="text-primary hover:underline" @click="editRow(row)">编辑</button><button v-if="canDelete" class="text-destructive hover:underline" @click="removeRow(row.id)">删除</button><span v-if="!canUpdate && !canDelete" class="text-muted-foreground">只读</span></td>
            </tr>
            <tr v-if="rows.length === 0"><td class="p-4 text-center text-muted-foreground" colspan="5">暂无数据</td></tr>
          </tbody>
        </table>
      </div>
      <div class="mt-4 flex items-center justify-end gap-3 text-sm">
        <button class="rounded-md border border-border bg-background px-3 py-1.5 text-foreground hover:bg-accent disabled:opacity-40" :disabled="page <= 1" @click="page--; loadPage()">上一页</button>
        <span class="text-muted-foreground">第 {{ page }} 页</span>
        <button class="rounded-md border border-border bg-background px-3 py-1.5 text-foreground hover:bg-accent disabled:opacity-40" :disabled="page * size >= total" @click="page++; loadPage()">下一页</button>
      </div>
    </section>

    <aside class="rounded-lg border border-border bg-muted p-4 text-sm text-foreground">
      <div class="mb-2 text-muted-foreground">后端代码：backend/form-service/src/main/java/com/learning/cloud/FormController.java</div>
      <pre class="overflow-x-auto"><code>SELECT * FROM demo_form WHERE name LIKE ? ORDER BY id DESC LIMIT ? OFFSET ?</code></pre>
    </aside>
  </main>
</template>
