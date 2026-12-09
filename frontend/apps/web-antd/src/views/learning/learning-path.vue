<script setup lang="ts">
import { RouterLink } from 'vue-router';

const milestones = [
  { id: 'java-backend-from-zero', title: '第 0 站：装好环境、读懂项目', goal: '安装 JDK、IDEA、Docker Compose，认识模块边界、文件职责、常用注解；完成第一个分层接口。', kind: '必修' },
  { id: 'auth', title: '第 1 站：认证与 RBAC', goal: '理解登录、JWT、Filter、SecurityContext、角色权限和菜单为什么由后端控制。', kind: '安全基础' },
  { id: 'mysql', title: '第 2 站：表结构与 CRUD', goal: '先设计数据表，再从 DTO、Controller、Service、Mapper 到 VO 写完一条接口。', kind: '数据基础' },
  { id: 'gateway', title: '第 3 站：Gateway 网关', goal: '理解浏览器请求怎样进入网关、根据路径转发到服务，以及跨域和统一过滤器。', kind: '微服务入口' },
  { id: 'nacos', title: '第 4 站：Nacos 注册与配置', goal: '让服务注册、发现并读取配置；能区分本机 IDEA 地址与 Compose 容器地址。', kind: '服务治理' },
  { id: 'openfeign', title: '第 5 站：OpenFeign 服务调用', goal: '声明远程接口、按服务名调用，并为超时、错误和幂等设置边界。', kind: '服务通信' },
  { id: 'redis', title: '第 6 站：Redis 缓存与高可用', goal: '从 key 设计、TTL、AOF 学到主从复制和 Sentinel 故障转移。', kind: '缓存与可用性' },
  { id: 'seckill', title: '第 7 站：电商全链路与高并发秒杀', goal: '从商品上下架、购物车、下单、库存预留、支付账本到超时取消，观察 Outbox、RabbitMQ、Redis 闸门和 Saga 补偿。', kind: '综合实战' },
  { id: 'mq', title: '第 8 站：消息队列', goal: '掌握生产确认、消费 ACK、幂等、重试、死信与 Outbox 的用途。', kind: '异步处理' },
  { id: 'logging', title: '第 9 站：日志与审计', goal: '区分服务运行日志、业务审计和链路追踪，并阅读分页审计记录。', kind: '可观测性' },
  { id: 'ai-rag', title: '第 10 站：AI 对话与 RAG', goal: '学习 Dify 服务端接入、SSE 会话、编辑分支、知识库 API 密钥和后端持久化。', kind: 'AI 应用' },
  { id: 'deploy', title: '第 11 站：Compose、Nginx、Kubernetes', goal: '从本机依赖启动、容器网络到生产部署对象，建立完整交付流程。', kind: '交付上线' },
];
</script>

<template>
  <main class="space-y-6 p-6 text-foreground">
    <header class="rounded-xl border border-border bg-card p-6 text-card-foreground">
      <p class="text-sm font-medium text-primary">Java / Spring Cloud 学习地图</p>
      <h1 class="mt-2 text-3xl font-semibold">从 0 到能独立写后端接口</h1>
      <p class="mt-3 max-w-4xl leading-7 text-muted-foreground">按依赖顺序学习：先能启动并看懂项目，再写单体里的分层接口，随后加入数据库、网关、服务发现、服务间调用、缓存、消息队列与部署。每一步都能在本项目找到真实文件继续读。</p>
      <div class="mt-5 flex flex-wrap gap-3">
        <RouterLink to="/learning/java-backend-from-zero" class="rounded-md bg-primary px-4 py-2 font-medium text-primary-foreground">先读：Java 后端从零开始</RouterLink>
        <RouterLink to="/learning/seckill" class="rounded-md border border-border px-4 py-2 font-medium">直接看：秒杀完整实战</RouterLink>
      </div>
    </header>

    <section class="rounded-xl border border-border bg-card p-5 text-card-foreground">
      <h2 class="text-lg font-semibold">整个项目中，一次接口调用会经过这些位置</h2>
      <p class="mt-1 text-sm text-muted-foreground">先在单体里理解每一层的职责，再学习 Gateway 与其他微服务；不是把所有代码堆到一个类里。</p>
      <div class="mt-4 overflow-x-auto">
        <svg class="min-w-[900px]" viewBox="0 0 1120 190" role="img" aria-label="浏览器请求通过网关、Controller、DTO、Service、Mapper、Entity 到 MySQL，再由 VO 返回">
          <defs><marker id="path-arrow" markerWidth="10" markerHeight="10" refX="8" refY="3" orient="auto"><path d="M0 0 L0 6 L9 3 z" fill="hsl(var(--muted-foreground))" /></marker></defs>
          <g fill="hsl(var(--card))" stroke="hsl(var(--border))" stroke-width="2">
            <rect x="15" y="38" width="135" height="70" rx="10"/><rect x="175" y="38" width="135" height="70" rx="10"/><rect x="335" y="38" width="135" height="70" rx="10"/><rect x="495" y="38" width="135" height="70" rx="10"/><rect x="655" y="38" width="135" height="70" rx="10"/><rect x="815" y="38" width="135" height="70" rx="10"/><rect x="975" y="38" width="130" height="70" rx="10"/>
          </g>
          <g fill="none" stroke="hsl(var(--muted-foreground))" stroke-width="2" marker-end="url(#path-arrow)"><path d="M150 73 H170"/><path d="M310 73 H330"/><path d="M470 73 H490"/><path d="M630 73 H650"/><path d="M790 73 H810"/><path d="M950 73 H970"/></g>
          <g fill="hsl(var(--foreground))" font-size="15" font-weight="600" text-anchor="middle"><text x="82" y="66"><tspan x="82">浏览器</tspan><tspan x="82" dy="22">HTTP JSON</tspan></text><text x="242" y="66"><tspan x="242">Gateway</tspan><tspan x="242" dy="22">8081 路由</tspan></text><text x="402" y="66"><tspan x="402">Controller</tspan><tspan x="402" dy="22">HTTP 边界</tspan></text><text x="562" y="66"><tspan x="562">DTO / VO</tspan><tspan x="562" dy="22">输入 / 输出</tspan></text><text x="722" y="66"><tspan x="722">Service</tspan><tspan x="722" dy="22">业务规则</tspan></text><text x="882" y="66"><tspan x="882">Mapper</tspan><tspan x="882" dy="22">数据库访问</tspan></text><text x="1040" y="66"><tspan x="1040">MySQL</tspan><tspan x="1040" dy="22">持久化</tspan></text></g>
          <text x="560" y="155" fill="hsl(var(--muted-foreground))" font-size="14" text-anchor="middle">Entity 对应数据库记录；Controller 把结果转换成 VO，再经 Gateway 返回 JSON。</text>
        </svg>
      </div>
    </section>

    <section class="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
      <RouterLink v-for="(item, index) in milestones" :key="item.id" :to="`/learning/${item.id}`" class="group rounded-xl border border-border bg-card p-5 text-card-foreground transition-colors hover:bg-accent">
        <div class="flex items-center justify-between gap-3"><span class="text-xs font-semibold text-primary">{{ String(index).padStart(2, '0') }} · {{ item.kind }}</span><span class="text-muted-foreground transition-transform group-hover:translate-x-1">→</span></div>
        <h2 class="mt-3 font-semibold">{{ item.title }}</h2>
        <p class="mt-2 text-sm leading-6 text-muted-foreground">{{ item.goal }}</p>
      </RouterLink>
    </section>

    <section class="grid gap-5 xl:grid-cols-2">
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">每个阶段按这个节奏学</h2>
        <ol class="mt-3 list-decimal space-y-2 pl-5 text-sm leading-6 text-muted-foreground">
          <li>先说清楚要解决的业务问题，以及请求和数据是什么。</li>
          <li>从 Controller 开始沿着调用链读到数据库，不要跳着背注解。</li>
          <li>照教程复制一个小接口，再改字段、校验规则和查询条件。</li>
          <li>用 IDEA Run 启动；用浏览器/API 请求看响应；用 HexHub 核对数据库。</li>
          <li>最后主动制造重复请求、无权限、库存不足、服务不可用等失败场景。</li>
        </ol>
      </article>
      <article class="rounded-xl border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">建议完成标准</h2>
        <ul class="mt-3 list-disc space-y-2 pl-5 text-sm leading-6 text-muted-foreground">
          <li>能从 URL 找到 Controller，并说出请求对象如何传到 Service。</li>
          <li>能解释每个文件为什么存在，以及哪层不应该写 SQL 或 HTTP 细节。</li>
          <li>能设计表、主键、唯一约束、索引和分页查询，并验证执行计划。</li>
          <li>能说明服务拆分后数据归属、调用依赖和最终一致性边界。</li>
          <li>能从 IDEA 日志、HTTP 状态码和数据库记录定位一次错误。</li>
        </ul>
      </article>
    </section>
  </main>
</template>
