package com.learning.cloud.controller;

import com.learning.cloud.service.ElasticsearchDemoService;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "app.elasticsearch.enabled", havingValue = "true")
@RequestMapping("/api/search-demo")
public class ElasticsearchDemoController {
  private final ElasticsearchDemoService search;
  public ElasticsearchDemoController(ElasticsearchDemoService search) { this.search = search; }

  @GetMapping
  @PreAuthorize("hasAuthority('form:read')")
  public Map<String, Object> search(@RequestParam(defaultValue = "") String keyword,
      @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
    return search.search(keyword, page, size);
  }

  @PostMapping("/reindex")
  @PreAuthorize("hasAuthority('form:create')")
  public Map<String, Object> reindex() { return search.reindex(); }
}
