package com.learning.cloud.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/** One-use tickets keep long-lived JWTs out of WebSocket URLs and access logs. */
@Service
public class WebSocketTicketService {
  private static final Duration TICKET_TTL = Duration.ofSeconds(30);
  private static final String KEY_PREFIX = "websocket:ticket:";
  private final StringRedisTemplate redis;
  private final SecureRandom random = new SecureRandom();

  public WebSocketTicketService(StringRedisTemplate redis) {
    this.redis = redis;
  }

  public String issue(String username) {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    redis.opsForValue().set(KEY_PREFIX + ticket, username, TICKET_TTL);
    return ticket;
  }

  public String consume(String ticket) {
    if (ticket == null || ticket.length() > 100) return null;
    return redis.opsForValue().getAndDelete(KEY_PREFIX + ticket);
  }
}
