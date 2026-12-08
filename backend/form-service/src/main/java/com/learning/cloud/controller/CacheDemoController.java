package com.learning.cloud.controller;

import com.learning.cloud.service.CacheDefenseService;
import com.learning.cloud.vo.CacheDemoFormVo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cache-demo")
public class CacheDemoController {
  private final CacheDefenseService cache;
  public CacheDemoController(CacheDefenseService cache) { this.cache = cache; }

  @GetMapping("/forms/{id}")
  @PreAuthorize("hasAuthority('form:read')")
  public CacheDemoFormVo find(@PathVariable long id) { return cache.get(id); }
}
