package com.learning.cloud.controller;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 后端权限码控制菜单返回；菜单 VO 保持 Vben 所需的动态路由 Map 结构。 */
@RestController
@RequestMapping("/api")
public class MenuController {
  @GetMapping({"/menu/all", "/menus"})
  public List<Map<String, Object>> menus(Authentication authentication) {
    Set<String> permissions = authentication.getAuthorities().stream()
        .map(org.springframework.security.core.GrantedAuthority::getAuthority).collect(Collectors.toSet());
    List<Map<String, Object>> lessons = List.of(
        lesson("LearningPath", "learning-path", "完整学习路线", "/learning/learning-path", "lucide:map"),
        lesson("JavaBackendFromZero", "java-backend-from-zero", "Java 后端从零开始", "/learning/java-backend-from-zero", "lucide:graduation-cap"),
        lesson("LearningOverview", "overview", "课程总览", "/learning/index", "lucide:book-open"),
        lesson("LearningRbac", "rbac", "RBAC 权限控制", "/learning/module", "lucide:key-round"),
        lesson("LearningAuth", "auth", "认证与授权", "/learning/module", "lucide:shield-check"),
        lesson("LearningNacos", "nacos", "Nacos 注册与配置", "/learning/module", "lucide:network"),
        lesson("LearningGateway", "gateway", "Gateway 网关", "/learning/module", "lucide:route"),
        lesson("LearningOpenFeign", "openfeign", "OpenFeign 服务调用", "/learning/module", "lucide:waypoints"),
        lesson("LearningMysql", "mysql", "MySQL 与分页 CRUD", "/learning/module", "lucide:database"),
        lesson("LearningRedis", "redis", "Redis 缓存与高可用", "/learning/module", "lucide:layers"),
        lesson("LearningSeckill", "seckill", "秒杀完整示例", "/learning/module", "lucide:zap"),
        lesson("LearningMq", "mq", "消息队列", "/learning/module", "lucide:mail"),
        lesson("LearningTransactions", "transactions", "资金交易与最终一致性", "/learning/module", "lucide:arrow-left-right"),
        lesson("LearningCacheDefense", "cache-defense", "缓存穿透、击穿与雪崩", "/learning/module", "lucide:shield-alert"),
        lesson("LearningElasticsearch", "elasticsearch", "Elasticsearch 搜索优化", "/learning/module", "lucide:search"),
        lesson("LearningJvm", "jvm", "JVM 调优与 Full GC 排查", "/learning/module", "lucide:activity"),
        lesson("LearningConcurrency", "concurrency", "Java 并发与线程池", "/learning/module", "lucide:workflow"),
        lesson("LearningLogging", "logging", "日志与链路追踪", "/learning/module", "lucide:scroll-text"),
        lesson("LearningAiRag", "ai-rag", "AI 对话与 RAG 后端", "/learning/module", "lucide:brain-circuit"),
        lesson("LearningDeploy", "deploy", "Nginx、Docker 与 Kubernetes", "/learning/module", "lucide:container"));
    Map<String, Object> learning = Map.of("name", "LearningRoute", "path", "/learning", "children", lessons,
        "meta", Map.of("title", "后端学习路线", "icon", "lucide:book-open", "order", 1));

    java.util.ArrayList<Map<String, Object>> examples = new java.util.ArrayList<>();
    examples.add(Map.of("name", "AmapExample", "path", "amap", "component", "/examples/amap/index",
        "meta", Map.of("title", "高德地图", "icon", "lucide:map-pin")));
    if (permissions.contains("code:snippet")) examples.add(Map.of("name", "CodePlayground", "path", "code-playground",
        "component", "/examples/code-playground/index",
        "meta", Map.of("title", "代码练习台", "icon", "lucide:code-xml")));
    if (permissions.contains("form:read")) examples.add(Map.of("name", "DemoForms", "path", "forms",
        "component", "/examples/forms/index", "meta", Map.of("title", "分页 CRUD", "icon", "lucide:table")));
    if (permissions.contains("ai:chat")) {
      examples.add(Map.of("name", "AiChat", "path", "ai-chat", "component", "/examples/ai/chat",
          "meta", Map.of("title", "AI 对话与 RAG", "icon", "lucide:bot")));
    }
    if (permissions.contains("knowledge:read")) {
      examples.add(Map.of("name", "KnowledgeBase", "path", "knowledge", "component", "/examples/ai/knowledge",
          "meta", Map.of("title", "Dify 知识库", "icon", "lucide:library-big")));
    }
    if (permissions.contains("commerce:use")) {
      examples.add(Map.of("name", "CommerceStore", "path", "commerce", "component", "/learning/module",
          "meta", Map.of("title", "电商完整流程", "icon", "lucide:shopping-cart")));
    }
    if (permissions.contains("rbac:manage")) examples.add(Map.of("name", "RbacAdmin", "path", "rbac",
        "component", "/examples/rbac/index", "meta", Map.of("title", "RBAC 权限管理", "icon", "lucide:key-round")));
    if (permissions.contains("rbac:manage")) examples.add(Map.of("name", "RbacOrganization", "path", "rbac-organization",
        "component", "/examples/rbac/organization", "meta", Map.of("title", "组织与部门", "icon", "lucide:network")));
    Map<String, Object> exampleMenu = Map.of("name", "Examples", "path", "/examples", "children", examples,
        "meta", Map.of("title", "功能示例", "icon", "lucide:layers", "order", 2));
    return List.of(learning, exampleMenu);
  }

  private Map<String, Object> lesson(String name, String path, String title, String component, String icon) {
    return Map.of("name", name, "path", path, "component", component,
        "meta", Map.of("title", title, "icon", icon));
  }
}
