<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';

import { backendLessons, type BackendLesson } from './lessons';

const route = useRoute();
const missingLesson: BackendLesson = {
  title: '未找到此课程',
  summary: '请从左侧后端学习路线菜单选择一个模块。',
  steps: [],
  configTitle: '后端配置示例',
  config: '',
  codeTitle: 'Java 示例',
  code: '',
  notes: [],
};
const lesson = computed(() => {
  const moduleId = route.path.split('/').at(-1) ?? '';
  return backendLessons[moduleId] ?? missingLesson;
});
</script>

<template>
  <main class="space-y-5 p-6 text-foreground">
    <header class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <p class="text-sm text-primary">Spring Cloud 后端教程</p>
      <h1 class="mt-2 text-2xl font-semibold">{{ lesson.title }}</h1>
      <p class="mt-2 text-muted-foreground">{{ lesson.summary }}</p>
    </header>

    <section class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="font-semibold">学习步骤</h2>
      <ol class="mt-3 list-decimal space-y-2 pl-5 text-muted-foreground">
        <li v-for="step in lesson.steps" :key="step">{{ step }}</li>
      </ol>
    </section>

    <section v-if="lesson.showRbacFlow" class="rounded-lg border border-border bg-card p-5 text-card-foreground">
      <h2 class="mb-4 font-semibold">RBAC 授权流程图</h2>
      <div class="overflow-x-auto">
        <svg class="min-w-[900px]" viewBox="0 0 1100 470" role="img" aria-label="用户登录后由 JWT 过滤器加载数据库角色权限，后端校验接口权限，同时返回菜单和权限码控制前端显示">
          <defs>
            <marker id="rbac-arrow" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto">
              <path d="M0,0 L0,6 L9,3 z" fill="hsl(var(--muted-foreground))" />
            </marker>
          </defs>
          <g fill="hsl(var(--card))" stroke="hsl(var(--border))" stroke-width="2">
            <rect x="20" y="32" width="160" height="76" rx="12" />
            <rect x="220" y="32" width="160" height="76" rx="12" />
            <rect x="420" y="32" width="190" height="76" rx="12" />
            <rect x="650" y="32" width="190" height="76" rx="12" />
            <rect x="880" y="32" width="195" height="76" rx="12" />
            <rect x="70" y="350" width="220" height="76" rx="12" />
            <rect x="440" y="350" width="220" height="76" rx="12" />
            <rect x="810" y="350" width="220" height="76" rx="12" />
          </g>
          <g fill="none" stroke="hsl(var(--muted-foreground))" stroke-width="2" marker-end="url(#rbac-arrow)">
            <path d="M180 70 H215" /><path d="M380 70 H415" /><path d="M610 70 H645" /><path d="M840 70 H875" />
            <path d="M745 110 V210 H180 V345" /><path d="M745 210 H550 V345" /><path d="M550 210 H920 V345" />
          </g>
          <g fill="hsl(var(--foreground))" font-size="16" font-weight="600" text-anchor="middle">
            <text x="100" y="64"><tspan x="100">登录用户</tspan><tspan x="100" dy="24">POST /login</tspan></text>
            <text x="300" y="64"><tspan x="300">签名 JWT</tspan><tspan x="300" dy="24">Bearer Token</tspan></text>
            <text x="515" y="64"><tspan x="515">JwtAuthFilter</tspan><tspan x="515" dy="24">验签、识别用户</tspan></text>
            <text x="745" y="64"><tspan x="745">MySQL RBAC</tspan><tspan x="745" dy="24">用户 → 角色 → 权限</tspan></text>
            <text x="977" y="64"><tspan x="977">SecurityContext</tspan><tspan x="977" dy="24">当前请求权限集</tspan></text>
            <text x="180" y="382"><tspan x="180">@PreAuthorize</tspan><tspan x="180" dy="24">后端强制授权</tspan></text>
            <text x="550" y="382"><tspan x="550">/api/menu/all</tspan><tspan x="550" dy="24">后端过滤左侧菜单</tspan></text>
            <text x="920" y="382"><tspan x="920">/api/auth/codes</tspan><tspan x="920" dy="24">v-access 控制按钮</tspan></text>
          </g>
          <g fill="hsl(var(--muted-foreground))" font-size="13" text-anchor="middle">
            <text x="550" y="235">认证成功后，权限由数据库关系表计算</text>
            <text x="180" y="455">拒绝无权 API 请求并返回 403</text>
            <text x="550" y="455">只返回用户可访问的路由</text>
            <text x="920" y="455">仅影响显示，不能代替后端校验</text>
          </g>
        </svg>
      </div>
    </section>

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.configTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.config }}</code></pre>
      </article>
      <article class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.codeTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.code }}</code></pre>
      </article>
    </section>

    <section v-if="lesson.extraCode" class="grid gap-5 xl:grid-cols-2">
      <article class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.extraTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.extraCode }}</code></pre>
      </article>
      <article v-if="lesson.frontendCode" class="min-w-0 rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">{{ lesson.frontendTitle }}</h2>
        <pre class="mt-3 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ lesson.frontendCode }}</code></pre>
      </article>
    </section>

    <aside class="rounded-lg border border-amber-500/30 bg-amber-500/5 p-5 text-foreground">
      <h2 class="font-semibold">实践提示</h2>
      <ul class="mt-3 list-disc space-y-2 pl-5 text-muted-foreground">
        <li v-for="note in lesson.notes" :key="note">{{ note }}</li>
      </ul>
    </aside>
  </main>
</template>
