package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.entity.DemoForm;
import com.learning.cloud.mapper.DemoFormMapper;
import com.learning.cloud.vo.CacheDemoFormVo;
import java.time.Duration;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** 缓存穿透负缓存、随机 TTL 防雪崩、单 key 互斥锁防击穿。 */
@Service
public class CacheDefenseService {
  private static final String MISS = "__NOT_FOUND__";
  private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>(
      "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);
  private final StringRedisTemplate redis;
  private final DemoFormMapper forms;
  private final ObjectMapper json;

  public CacheDefenseService(StringRedisTemplate redis, DemoFormMapper forms, ObjectMapper json) {
    this.redis = redis; this.forms = forms; this.json = json;
  }

  public CacheDemoFormVo get(long id) {
    if (id <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id 必须大于 0");
    String cacheKey = "learning:cache-demo:form:" + id;
    try {
      String cached = redis.opsForValue().get(cacheKey);
      if (cached != null) return decode(cached, id);
      String lockKey = cacheKey + ":lock";
      String token = UUID.randomUUID().toString();
      Boolean acquired = redis.opsForValue().setIfAbsent(lockKey, token, Duration.ofSeconds(3));
      if (Boolean.TRUE.equals(acquired)) {
        try {
          cached = redis.opsForValue().get(cacheKey); // Double-check：锁内再读一次，避免重复回源。
          if (cached != null) return decode(cached, id);
          return loadAndCache(id, cacheKey);
        } finally {
          redis.execute(UNLOCK, java.util.List.of(lockKey), token); // 只释放自己持有的锁。
        }
      }
      for (int attempt = 0; attempt < 30; attempt++) {
        try { Thread.sleep(100); } catch (InterruptedException ex) {
          Thread.currentThread().interrupt(); break;
        }
        cached = redis.opsForValue().get(cacheKey);
        if (cached != null) return decode(cached, id);
      }
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "热点缓存正在重建，请稍后重试");
    } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
      return fromDatabase(id); // Redis 故障时 fail-open 回源；生产环境还应限流保护数据库。
    }
  }

  private CacheDemoFormVo loadAndCache(long id, String key) {
    DemoForm form = forms.selectById(id);
    if (form == null) {
      redis.opsForValue().set(key, MISS, Duration.ofSeconds(30)); // 短期空值防止反复穿透。
      return new CacheDemoFormVo(id, "", "", null, false, false);
    }
    CacheDemoFormVo result = new CacheDemoFormVo(form.getId(), form.getName(), form.getDescription(),
        form.getCreatedAt(), false, true);
    try {
      long ttlSeconds = 300 + java.util.concurrent.ThreadLocalRandom.current().nextLong(0, 120);
      redis.opsForValue().set(key, json.writeValueAsString(result), Duration.ofSeconds(ttlSeconds));
      return result;
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("缓存序列化失败", ex);
    }
  }

  private CacheDemoFormVo fromDatabase(long id) {
    DemoForm form = forms.selectById(id);
    return form == null ? new CacheDemoFormVo(id, "", "", null, false, false)
        : new CacheDemoFormVo(form.getId(), form.getName(), form.getDescription(), form.getCreatedAt(), false, true);
  }

  private CacheDemoFormVo decode(String cached, long id) {
    if (MISS.equals(cached)) return new CacheDemoFormVo(id, "", "", null, true, false);
    try {
      CacheDemoFormVo value = json.readValue(cached, CacheDemoFormVo.class);
      return new CacheDemoFormVo(value.id(), value.name(), value.description(), value.createdAt(), true, value.found());
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("缓存格式错误", ex);
    }
  }
}
