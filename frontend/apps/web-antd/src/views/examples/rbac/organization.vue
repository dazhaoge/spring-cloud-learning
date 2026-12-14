<script setup lang="ts">
import { computed, onMounted, reactive, shallowRef } from 'vue';

import { Modal, Tree, message } from 'ant-design-vue';

import type { OrganizationTreeNode } from '#/api';
import {
  createDepartmentApi,
  createOrganizationApi,
  deleteDepartmentApi,
  deleteOrganizationApi,
  getOrganizationTreeApi,
  updateDepartmentApi,
  updateOrganizationApi,
} from '#/api';

type FormMode = 'view' | 'create-organization' | 'edit-organization' | 'create-department' | 'edit-department';
type NodeForm = {
  code: string;
  name: string;
  parentId: number | null;
  organizationId: number | null;
  sortOrder: number;
  enabled: boolean;
};

const tree = shallowRef<OrganizationTreeNode[]>([]);
const expandedKeys = shallowRef<(string | number)[]>([]);
const selectedKeys = shallowRef<(string | number)[]>([]);
const formMode = shallowRef<FormMode>('view');
const busy = shallowRef(false);
const form = reactive<NodeForm>({ code: '', name: '', parentId: null, organizationId: null, sortOrder: 0, enabled: true });

const allNodes = computed(() => flatten(tree.value));
const selectedNode = computed(() => allNodes.value.find((node) => node.key === selectedKeys.value[0]) ?? null);
const organizationOptions = computed(() => allNodes.value.filter((node) => node.type === 'organization'));
const departmentParentOptions = computed(() =>
  allNodes.value.filter((node) => node.type === 'department' && node.organizationId === form.organizationId),
);
const treeData = computed(() => tree.value.map(withTreeTitle));
const formVisible = computed(() => formMode.value !== 'view');

function flatten(nodes: OrganizationTreeNode[]): OrganizationTreeNode[] {
  return nodes.flatMap((node) => [node, ...flatten(node.children)]);
}

function withTreeTitle(node: OrganizationTreeNode): OrganizationTreeNode {
  const prefix = node.type === 'organization' ? '组织' : '部门';
  return { ...node, title: `${prefix} · ${node.title}`, children: node.children.map(withTreeTitle) };
}

async function loadTree(preferredKey?: string) {
  tree.value = await getOrganizationTreeApi();
  expandedKeys.value = allNodes.value.map((node) => node.key);
  const nextKey = preferredKey ?? (selectedNode.value ? selectedNode.value.key : allNodes.value[0]?.key);
  selectedKeys.value = nextKey && allNodes.value.some((node) => node.key === nextKey) ? [nextKey] : [];
}

function resetForm() {
  form.code = '';
  form.name = '';
  form.parentId = null;
  form.organizationId = null;
  form.sortOrder = 0;
  form.enabled = true;
}

function startCreateOrganization() {
  resetForm();
  formMode.value = 'create-organization';
}

function startCreateChildOrganization() {
  const parent = selectedNode.value;
  if (!parent || parent.type !== 'organization') {
    message.info('先在树中选择一个组织，才能添加下级组织');
    return;
  }
  resetForm();
  form.parentId = parent.id;
  formMode.value = 'create-organization';
}

function startCreateDepartment() {
  const parent = selectedNode.value;
  const organizationId = parent?.type === 'department' ? parent.organizationId : parent?.id;
  if (!organizationId) {
    message.info('请先选择一个组织或部门');
    return;
  }
  resetForm();
  form.organizationId = organizationId;
  form.parentId = parent?.type === 'department' ? parent.id : null;
  formMode.value = 'create-department';
}

function startEdit() {
  const node = selectedNode.value;
  if (!node) return;
  form.code = node.code;
  form.name = node.title;
  form.parentId = node.parentId;
  form.organizationId = node.organizationId;
  form.sortOrder = 0;
  form.enabled = node.enabled;
  formMode.value = node.type === 'organization' ? 'edit-organization' : 'edit-department';
}

function cancelEdit() {
  formMode.value = 'view';
}

function changeOrganization(event: Event) {
  const value = (event.target as HTMLSelectElement).value;
  form.organizationId = value ? Number(value) : null;
  form.parentId = null;
}

async function saveNode() {
  if (!form.code.trim() || !form.name.trim()) {
    message.warning('组织编码和名称不能为空');
    return;
  }
  busy.value = true;
  try {
    let saved: OrganizationTreeNode;
    const organizationRequest = {
      code: form.code.trim(), name: form.name.trim(), parentId: form.parentId,
      sortOrder: form.sortOrder, enabled: form.enabled,
    };
    if (formMode.value === 'create-organization') {
      saved = await createOrganizationApi(organizationRequest);
    } else if (formMode.value === 'edit-organization' && selectedNode.value) {
      saved = await updateOrganizationApi(selectedNode.value.id, organizationRequest);
    } else if ((formMode.value === 'create-department' || formMode.value === 'edit-department') && form.organizationId) {
      const departmentRequest = { ...organizationRequest, organizationId: form.organizationId };
      if (formMode.value === 'create-department') {
        saved = await createDepartmentApi(departmentRequest);
      } else if (selectedNode.value) {
        saved = await updateDepartmentApi(selectedNode.value.id, departmentRequest);
      } else {
        return;
      }
    } else {
      return;
    }
    message.success('组织架构已保存');
    formMode.value = 'view';
    await loadTree(saved.key);
  } finally {
    busy.value = false;
  }
}

function deleteSelectedNode() {
  const node = selectedNode.value;
  if (!node) return;
  Modal.confirm({
    title: `确认删除${node.type === 'organization' ? '组织' : '部门'}“${node.title}”？`,
    content: '存在下级节点或绑定人员时，后端会阻止删除。',
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      busy.value = true;
      try {
        await (node.type === 'organization' ? deleteOrganizationApi(node.id) : deleteDepartmentApi(node.id));
        message.success('节点已删除');
        selectedKeys.value = [];
        await loadTree();
      } finally {
        busy.value = false;
      }
    },
  });
}

onMounted(loadTree);
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header>
      <p class="text-sm text-primary">系统管理 · RBAC</p>
      <h1 class="mt-2 text-2xl font-semibold">组织与部门</h1>
      <p class="mt-2 text-muted-foreground">维护组织层级和组织内的部门树，再到“RBAC 角色与权限管理”给人员绑定组织、部门和角色。</p>
    </header>

    <section class="grid min-h-[32rem] gap-5 rounded-lg border border-border bg-card p-5 text-card-foreground xl:grid-cols-[minmax(18rem,0.8fr)_minmax(0,1.2fr)]">
      <div class="min-w-0 border-b border-border pb-5 xl:border-b-0 xl:border-r xl:pb-0 xl:pr-5">
        <div class="mb-4 flex flex-wrap gap-2">
          <button class="rounded-md bg-primary px-3 py-2 text-sm text-primary-foreground" @click="startCreateOrganization">新增根组织</button>
          <button class="rounded-md border border-border px-3 py-2 text-sm text-foreground hover:bg-accent" @click="startCreateChildOrganization">新增下级组织</button>
          <button class="rounded-md border border-border px-3 py-2 text-sm text-foreground hover:bg-accent" @click="startCreateDepartment">新增部门</button>
        </div>
        <Tree
          v-model:expanded-keys="expandedKeys"
          v-model:selected-keys="selectedKeys"
          :tree-data="treeData"
          :show-line="true"
          :block-node="true"
        />
        <p v-if="tree.length === 0" class="mt-4 text-sm text-muted-foreground">暂无组织，请先创建根组织。</p>
      </div>

      <div class="min-w-0">
        <template v-if="formVisible">
          <div class="mb-4 flex items-center justify-between gap-3">
            <div>
              <h2 class="font-semibold">{{ formMode.startsWith('create') ? '新增' : '编辑' }}{{ formMode.includes('organization') ? '组织' : '部门' }}</h2>
              <p class="mt-1 text-sm text-muted-foreground">保存时后端会校验编码唯一性、组织归属和父子关系。</p>
            </div>
            <button class="text-sm text-muted-foreground hover:text-foreground" @click="cancelEdit">取消</button>
          </div>
          <div class="grid gap-4 md:grid-cols-2">
            <label class="space-y-1 text-sm">编码<input v-model="form.code" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground" maxlength="80" /></label>
            <label class="space-y-1 text-sm">名称<input v-model="form.name" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground" maxlength="120" /></label>
            <label v-if="formMode.includes('organization')" class="space-y-1 text-sm">
              上级组织
              <select v-model.number="form.parentId" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground">
                <option :value="null">无（根组织）</option>
                <option v-for="node in organizationOptions" :key="node.id" :value="node.id" :disabled="node.id === selectedNode?.id">{{ node.title }}</option>
              </select>
            </label>
            <template v-else>
              <label class="space-y-1 text-sm">
                所属组织
                <select :value="form.organizationId ?? ''" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground" @change="changeOrganization">
                  <option value="">请选择组织</option>
                  <option v-for="node in organizationOptions" :key="node.id" :value="node.id">{{ node.title }}</option>
                </select>
              </label>
              <label class="space-y-1 text-sm">
                上级部门
                <select v-model.number="form.parentId" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground">
                  <option :value="null">无（组织直属部门）</option>
                  <option v-for="node in departmentParentOptions" :key="node.id" :value="node.id" :disabled="node.id === selectedNode?.id">{{ node.title }}</option>
                </select>
              </label>
            </template>
            <label class="space-y-1 text-sm">排序<input v-model.number="form.sortOrder" type="number" class="w-full rounded-md border border-input bg-background px-3 py-2 text-foreground" /></label>
            <label class="flex items-center gap-2 self-end pb-2 text-sm"><input v-model="form.enabled" type="checkbox" />启用</label>
          </div>
          <button class="mt-5 rounded-md bg-primary px-4 py-2 text-primary-foreground disabled:opacity-50" :disabled="busy" @click="saveNode">{{ busy ? '保存中…' : '保存' }}</button>
        </template>

        <template v-else-if="selectedNode">
          <div class="mb-5 flex flex-wrap items-center justify-between gap-3">
            <div>
              <span class="rounded-full bg-primary/10 px-2 py-1 text-xs text-primary">{{ selectedNode.type === 'organization' ? '组织' : '部门' }}</span>
              <h2 class="mt-2 text-xl font-semibold">{{ selectedNode.title }}</h2>
              <p class="mt-1 text-sm text-muted-foreground">编码：{{ selectedNode.code }}</p>
            </div>
            <div class="flex gap-2">
              <button class="rounded-md border border-border px-3 py-2 text-sm hover:bg-accent" @click="startEdit">编辑</button>
              <button class="rounded-md border border-destructive/40 px-3 py-2 text-sm text-destructive hover:bg-destructive/10" @click="deleteSelectedNode">删除</button>
            </div>
          </div>
          <dl class="grid gap-4 rounded-md border border-border p-4 text-sm sm:grid-cols-2">
            <div><dt class="text-muted-foreground">节点类型</dt><dd class="mt-1">{{ selectedNode.type === 'organization' ? '组织' : '部门' }}</dd></div>
            <div><dt class="text-muted-foreground">状态</dt><dd class="mt-1">{{ selectedNode.enabled ? '启用' : '停用' }}</dd></div>
            <div><dt class="text-muted-foreground">节点 ID</dt><dd class="mt-1">{{ selectedNode.id }}</dd></div>
            <div><dt class="text-muted-foreground">父节点 ID</dt><dd class="mt-1">{{ selectedNode.parentId ?? '根节点' }}</dd></div>
          </dl>
          <aside class="mt-5 rounded-md border border-border bg-muted p-4 text-sm">
            <h3 class="font-medium">人员关联规则</h3>
            <p class="mt-2 text-muted-foreground">一个人员最多归属一个组织和一个部门，并可关联多个角色。选择部门时必须同时选择其所属组织。仍有子节点或人员引用时，组织/部门不能删除。</p>
          </aside>
        </template>
        <p v-else class="rounded-md border border-dashed border-border p-8 text-center text-sm text-muted-foreground">从左侧树选择组织或部门，查看详情并进行维护。</p>
      </div>
    </section>

    <aside class="rounded-lg border border-border bg-muted p-4 text-sm text-foreground">
      <h2 class="font-semibold">后端接口与权限</h2>
      <pre class="mt-2 overflow-x-auto text-muted-foreground"><code>GET    /api/admin/rbac/organization-tree
POST   /api/admin/rbac/organizations
PUT    /api/admin/rbac/organizations/{id}
DELETE /api/admin/rbac/organizations/{id}
POST   /api/admin/rbac/departments
PUT    /api/admin/rbac/departments/{id}
DELETE /api/admin/rbac/departments/{id}
权限要求：rbac:manage</code></pre>
    </aside>
  </main>
</template>
