<script setup lang="ts">
import { computed, onMounted, reactive, ref, shallowRef } from 'vue';
import { RouterLink } from 'vue-router';

import {
  Button,
  Checkbox,
  CheckboxGroup,
  Collapse,
  CollapsePanel,
  Empty,
  Input,
  Modal,
  Select,
  Table,
  TabPane,
  Tabs,
  Tag,
  TreeSelect,
} from 'ant-design-vue';

import type { OrganizationTreeNode, RbacOverview, RbacPermission, RbacRole, RbacUser } from '#/api';
import {
  assignRolePermissionsApi,
  assignUserOrganizationRolesApi,
  getOrganizationTreeApi,
  getRbacOverviewApi,
} from '#/api';

interface PermissionGroup {
  resource: string;
  permissions: RbacPermission[];
}

interface OrganizationTreeOption {
  key: string;
  value: string;
  title: string;
  children: OrganizationTreeOption[];
}

const data = ref<RbacOverview | null>(null);
const organizationTree = shallowRef<OrganizationTreeNode[]>([]);
const busyKey = shallowRef('');
const notice = shallowRef('');
const activeTab = shallowRef('users');
const keyword = shallowRef('');
const organizationFilter = shallowRef<number | undefined>();
const assignmentOpen = shallowRef(false);
const selectedUser = shallowRef<RbacUser | null>(null);
const permissionKeywords = reactive<Record<number, string>>({});
const assignmentDraft = reactive({ organizationNodeKey: undefined as string | undefined, roleIds: [] as number[] });

const organizationNodes = computed(() => flattenTree(organizationTree.value));
const organizationTreeOptions = computed(() => organizationTree.value.map(toTreeOption));
const organizationOptions = computed(() =>
  organizationNodes.value
    .filter((node) => node.type === 'organization' && node.enabled)
    .map((node) => ({ label: node.title, value: node.id })),
);
const filteredUsers = computed(() => {
  const users = data.value?.users ?? [];
  const normalizedKeyword = keyword.value.trim().toLocaleLowerCase();
  return users.filter((user) => {
    const matchesKeyword = normalizedKeyword.length === 0
      || user.username.toLocaleLowerCase().includes(normalizedKeyword)
      || user.displayName.toLocaleLowerCase().includes(normalizedKeyword);
    const matchesOrganization = organizationFilter.value === undefined
      || user.organizationId === organizationFilter.value;
    return matchesKeyword && matchesOrganization;
  });
});
const permissionGroups = computed<PermissionGroup[]>(() => {
  const grouped = new Map<string, RbacPermission[]>();
  for (const permission of data.value?.permissions ?? []) {
    const permissions = grouped.get(permission.resource) ?? [];
    permissions.push(permission);
    grouped.set(permission.resource, permissions);
  }
  return [...grouped.entries()]
    .toSorted(([left], [right]) => left.localeCompare(right, 'zh-CN'))
    .map(([resource, permissions]) => ({ resource, permissions }));
});

const userColumns = [
  { title: '账号', dataIndex: 'username', key: 'username', width: 150 },
  { title: '人员', dataIndex: 'displayName', key: 'displayName', width: 160 },
  { title: '组织', dataIndex: 'organizationName', key: 'organizationName', width: 170 },
  { title: '部门', dataIndex: 'departmentName', key: 'departmentName', width: 170 },
  { title: '角色', dataIndex: 'roleIds', key: 'roles', width: 250 },
  { title: '操作', key: 'actions', width: 100, fixed: 'right' as const },
];
const tablePagination = {
  pageSize: 8,
  showSizeChanger: true,
  showTotal: (total: number) => `共 ${total} 人`,
};

function flattenTree(nodes: OrganizationTreeNode[]): OrganizationTreeNode[] {
  return nodes.flatMap((node) => [node, ...flattenTree(node.children)]);
}

function toTreeOption(node: OrganizationTreeNode): OrganizationTreeOption {
  return {
    key: node.key,
    value: node.key,
    title: `${node.type === 'organization' ? '组织' : '部门'} · ${node.title}`,
    children: node.children.map(toTreeOption),
  };
}

async function load() {
  const [overview, tree] = await Promise.all([getRbacOverviewApi(), getOrganizationTreeApi()]);
  data.value = overview;
  organizationTree.value = tree;
}

function roleNames(user: RbacUser) {
  return (data.value?.roles ?? []).filter((role) => user.roleIds.includes(role.id));
}

function asRbacUser(record: Record<string, unknown>): RbacUser {
  return record as unknown as RbacUser;
}

function userRowKey(user: RbacUser) {
  return user.id;
}

function openAssignment(user: RbacUser) {
  selectedUser.value = user;
  if (user.departmentId) {
    assignmentDraft.organizationNodeKey = `department-${user.departmentId}`;
  } else if (user.organizationId) {
    assignmentDraft.organizationNodeKey = `organization-${user.organizationId}`;
  } else {
    assignmentDraft.organizationNodeKey = undefined;
  }
  assignmentDraft.roleIds = [...user.roleIds];
  assignmentOpen.value = true;
}

function closeAssignment() {
  assignmentOpen.value = false;
  selectedUser.value = null;
}

async function saveUserAssignment() {
  const user = selectedUser.value;
  if (!user) return;

  const selectedNode = organizationNodes.value.find((node) => node.key === assignmentDraft.organizationNodeKey);
  let organizationId: number | null = null;
  let departmentId: number | null = null;
  if (selectedNode?.type === 'organization') {
    organizationId = selectedNode.id;
  } else if (selectedNode?.type === 'department') {
    organizationId = selectedNode.organizationId;
    departmentId = selectedNode.id;
  }

  busyKey.value = 'user-assignment';
  try {
    await assignUserOrganizationRolesApi(user.id, {
      organizationId,
      departmentId,
      roleIds: assignmentDraft.roleIds,
    });
    notice.value = `已保存 ${user.username} 的组织、部门和角色`;
    assignmentOpen.value = false;
    selectedUser.value = null;
    await load();
  } finally {
    busyKey.value = '';
  }
}

function permissionsForResource(role: RbacRole, group: PermissionGroup) {
  const query = (permissionKeywords[role.id] ?? '').trim().toLocaleLowerCase();
  if (!query) return group.permissions;
  return group.permissions.filter((permission) =>
    permission.name.toLocaleLowerCase().includes(query)
      || permission.code.toLocaleLowerCase().includes(query),
  );
}

function selectedResourceCount(role: RbacRole, group: PermissionGroup) {
  return group.permissions.filter((permission) => role.permissionCodes.includes(permission.code)).length;
}

function setResourceSelection(role: RbacRole, group: PermissionGroup, selected: boolean) {
  const codes = new Set(role.permissionCodes);
  for (const permission of group.permissions) {
    if (selected) codes.add(permission.code);
    else codes.delete(permission.code);
  }
  role.permissionCodes = [...codes];
}

async function saveRolePermissions(role: RbacRole) {
  busyKey.value = `role-${role.id}`;
  try {
    await assignRolePermissionsApi(role.id, role.permissionCodes);
    notice.value = `已保存 ${role.name} 的权限`;
    await load();
  } finally {
    busyKey.value = '';
  }
}

onMounted(load);
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <p class="text-sm text-primary">系统管理 · 仅管理员可见</p>
        <h1 class="mt-2 text-2xl font-semibold">RBAC 角色与权限管理</h1>
        <p class="mt-2 text-muted-foreground">在人员授权中维护组织、部门和角色；在角色权限中按资源配置后端权限码。</p>
      </div>
      <RouterLink to="/examples/rbac-organization" class="text-sm text-primary hover:underline">
        维护组织与部门 →
      </RouterLink>
    </header>

    <p v-if="notice" class="rounded-md border border-border bg-card p-3 text-sm text-foreground">{{ notice }}</p>

    <section class="rounded-lg border border-border bg-card p-4 text-card-foreground sm:p-5">
      <Tabs v-model:active-key="activeTab" animated>
        <TabPane key="users" tab="人员授权">
          <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 class="font-semibold">人员、组织与角色</h2>
              <p class="mt-1 text-sm text-muted-foreground">筛选人员后编辑一次提交；组织与部门通过树形选择器关联。</p>
            </div>
            <span class="text-sm text-muted-foreground">显示 {{ filteredUsers.length }} / {{ data?.users.length ?? 0 }} 人</span>
          </div>
          <div class="mb-4 grid gap-3 sm:grid-cols-[minmax(14rem,1fr)_minmax(12rem,0.6fr)]">
            <Input v-model:value="keyword" allow-clear placeholder="搜索账号或姓名" aria-label="搜索账号或姓名" />
            <Select
              v-model:value="organizationFilter"
              allow-clear
              show-search
              option-filter-prop="label"
              :options="organizationOptions"
              placeholder="全部组织"
              aria-label="按组织筛选人员"
            />
          </div>

          <Table
            :columns="userColumns"
            :data-source="filteredUsers"
            :row-key="userRowKey"
            :pagination="tablePagination"
            :scroll="{ x: 1000 }"
            size="middle"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'roles'">
                <div class="flex flex-wrap gap-1">
                  <Tag v-for="role in roleNames(asRbacUser(record))" :key="role.id" color="blue">{{ role.name }}</Tag>
                  <span v-if="roleNames(asRbacUser(record)).length === 0" class="text-muted-foreground">未分配</span>
                </div>
              </template>
              <template v-else-if="column.key === 'organizationName'">
                <span>{{ record.organizationName || '未分配' }}</span>
              </template>
              <template v-else-if="column.key === 'departmentName'">
                <span>{{ record.departmentName || '未分配' }}</span>
              </template>
              <template v-else-if="column.key === 'actions'">
                <Button type="link" :disabled="busyKey !== ''" @click="openAssignment(asRbacUser(record))">编辑授权</Button>
              </template>
            </template>
          </Table>
        </TabPane>

        <TabPane key="roles" tab="角色与权限">
          <div class="mb-4">
            <h2 class="font-semibold">按资源维护角色权限</h2>
            <p class="mt-1 text-sm text-muted-foreground">展开资源分组查看权限说明，支持单项勾选或整组全选/清空。</p>
          </div>
          <Empty v-if="(data?.roles.length ?? 0) === 0" description="暂无角色" />
          <div v-else class="space-y-4">
            <article v-for="role in data?.roles ?? []" :key="role.id" class="rounded-lg border border-border p-4">
              <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h3 class="font-medium">{{ role.name }}</h3>
                  <code class="text-xs text-muted-foreground">{{ role.code }}</code>
                </div>
                <div class="flex items-center gap-3">
                  <span class="text-sm text-muted-foreground">已选 {{ role.permissionCodes.length }} 项</span>
                  <Button
                    type="primary"
                    :loading="busyKey === `role-${role.id}`"
                    :disabled="busyKey !== '' && busyKey !== `role-${role.id}`"
                    @click="saveRolePermissions(role)"
                  >
                    保存权限
                  </Button>
                </div>
              </div>

              <Collapse :bordered="false">
                <CollapsePanel v-for="group in permissionGroups" :key="group.resource">
                  <template #header>
                    <div class="flex flex-wrap items-center gap-2">
                      <span class="font-medium">{{ group.resource }}</span>
                      <Tag>{{ selectedResourceCount(role, group) }} / {{ group.permissions.length }}</Tag>
                    </div>
                  </template>
                  <div class="mb-3 flex flex-wrap items-center justify-between gap-2">
                    <Input
                      v-model:value="permissionKeywords[role.id]"
                      allow-clear
                      class="max-w-sm"
                      placeholder="筛选权限名称或权限码"
                      :aria-label="`筛选 ${group.resource} 权限`"
                    />
                    <div class="flex gap-2">
                      <Button size="small" @click="setResourceSelection(role, group, true)">全选本组</Button>
                      <Button size="small" @click="setResourceSelection(role, group, false)">清空本组</Button>
                    </div>
                  </div>
                  <CheckboxGroup v-model:value="role.permissionCodes" class="grid gap-2 sm:grid-cols-2 xl:grid-cols-3">
                    <Checkbox
                      v-for="permission in permissionsForResource(role, group)"
                      :key="permission.code"
                      :value="permission.code"
                    >
                      <span class="ml-1">{{ permission.name }}</span>
                      <code class="ml-1 text-xs text-muted-foreground">{{ permission.code }}</code>
                    </Checkbox>
                  </CheckboxGroup>
                  <p v-if="permissionsForResource(role, group).length === 0" class="py-3 text-sm text-muted-foreground">
                    没有匹配的权限
                  </p>
                </CollapsePanel>
              </Collapse>
            </article>
          </div>
        </TabPane>
      </Tabs>
    </section>

    <aside class="rounded-lg border border-border bg-muted p-4 text-sm text-foreground">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 class="font-semibold">权限校验说明</h2>
          <p class="mt-1 text-muted-foreground">前端控制菜单与按钮展示；后端仍通过 Spring Security 权限码执行最终校验。</p>
        </div>
        <Tag color="blue">rbac:manage</Tag>
      </div>
      <pre class="mt-3 overflow-x-auto text-muted-foreground"><code>GET  /api/admin/rbac
PUT  /api/admin/rbac/users/{userId}/assignment
PUT  /api/admin/rbac/roles/{roleId}/permissions</code></pre>
    </aside>

    <Modal
      v-model:open="assignmentOpen"
      title="编辑人员授权"
      ok-text="保存授权"
      cancel-text="取消"
      :confirm-loading="busyKey === 'user-assignment'"
      :ok-button-props="{ disabled: busyKey !== '' && busyKey !== 'user-assignment' }"
      @ok="saveUserAssignment"
      @cancel="closeAssignment"
    >
      <template v-if="selectedUser">
        <div class="mb-5 rounded-md bg-muted p-3">
          <div class="font-medium">{{ selectedUser.displayName }}</div>
          <div class="text-sm text-muted-foreground">{{ selectedUser.username }}</div>
        </div>
        <label class="mb-5 block space-y-2 text-sm">
          <span class="font-medium">组织 / 部门</span>
          <TreeSelect
            v-model:value="assignmentDraft.organizationNodeKey"
            allow-clear
            show-search
            tree-default-expand-all
            :tree-data="organizationTreeOptions"
            placeholder="选择组织或部门；清空表示未分配"
            class="w-full"
          />
          <span class="block text-xs text-muted-foreground">选择组织代表人员仅归属组织；选择部门会同时绑定该部门所属组织。</span>
        </label>
        <div class="space-y-2">
          <div>
            <span class="font-medium">角色</span>
            <p class="text-xs text-muted-foreground">勾选即可多选，无需按住 Ctrl。</p>
          </div>
          <CheckboxGroup v-model:value="assignmentDraft.roleIds" class="grid gap-2 sm:grid-cols-2">
            <Checkbox v-for="role in data?.roles ?? []" :key="role.id" :value="role.id">
              <span class="ml-1">{{ role.name }}</span>
              <code class="ml-1 text-xs text-muted-foreground">{{ role.code }}</code>
            </Checkbox>
          </CheckboxGroup>
        </div>
      </template>
    </Modal>
  </main>
</template>
