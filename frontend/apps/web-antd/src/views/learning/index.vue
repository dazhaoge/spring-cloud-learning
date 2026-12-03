<script setup lang="ts">
import { RouterLink } from 'vue-router';

import { backendLessons } from './lessons';

const modules = Object.entries(backendLessons);
const applicationCode = `@SpringBootApplication\npublic class LearningApplication {\n  public static void main(String[] args) {\n    SpringApplication.run(LearningApplication.class, args);\n  }\n}\n\n@RestController\n@RequestMapping("/api/hello")\nclass HelloController {\n  @GetMapping\n  Map<String, String> hello() {\n    return Map.of("message", "Hello, Spring Cloud");\n  }\n}`;
</script>

<template>
  <main class="space-y-6 p-6 text-foreground">
    <header>
      <p class="text-sm text-primary">Spring Cloud 后端教程</p>
      <h1 class="mt-2 text-2xl font-semibold">后端学习路线</h1>
      <p class="mt-2 text-muted-foreground">从 Spring Boot 接口开始，逐步学习微服务配置、服务调用、数据存储、消息处理与部署。</p>
    </header>

    <section class="grid gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">一个最小的后端接口</h2>
        <p class="mt-2 text-sm text-muted-foreground">Controller 接收 HTTP 请求，调用服务层处理业务，再返回响应对象。</p>
        <pre class="mt-4 overflow-auto rounded-md bg-muted p-4 text-sm text-foreground"><code>{{ applicationCode }}</code></pre>
      </article>
      <article class="rounded-lg border border-border bg-card p-5 text-card-foreground">
        <h2 class="font-semibold">推荐学习顺序</h2>
        <ol class="mt-3 list-decimal space-y-2 pl-5 text-muted-foreground">
          <li>先理解认证、安全边界和后端接口分层。</li>
          <li>再配置 Nacos、Gateway 和 OpenFeign，理解服务注册、路由与调用。</li>
          <li>最后学习 MySQL、Redis、消息队列、日志以及容器化部署。</li>
        </ol>
        <p class="mt-4 rounded-md bg-muted p-3 text-sm text-muted-foreground">每个模块页面提供后端 application.yml 配置、Java 代码和实践注意事项。示例用于讲解服务端写法，不是前端请求接口的演示。</p>
      </article>
    </section>

    <section>
      <h2 class="mb-3 font-semibold">课程模块</h2>
      <div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        <RouterLink
          v-for="[id, module] in modules"
          :key="id"
          :to="`/learning/${id}`"
          class="rounded-lg border border-border bg-card p-4 text-card-foreground transition-colors hover:bg-accent"
        >
          <h3 class="font-medium">{{ module.title }}</h3>
          <p class="mt-2 line-clamp-2 text-sm text-muted-foreground">{{ module.summary }}</p>
        </RouterLink>
      </div>
    </section>
  </main>
</template>
