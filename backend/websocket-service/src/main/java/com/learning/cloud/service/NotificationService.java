package com.learning.cloud.service;

import com.learning.cloud.api.PageQuery;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.dto.NotificationPushEvent;
import com.learning.cloud.mapper.NotificationMapper;
import com.learning.cloud.vo.NotificationVo;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
  private final NotificationMapper mapper;

  public NotificationService(NotificationMapper mapper) {
    this.mapper = mapper;
  }

  @Transactional
  public NotificationVo save(NotificationPushEvent event) {
    if (event.eventId() == null || event.eventId().isBlank()
        || event.username() == null || event.username().isBlank()) {
      throw new IllegalArgumentException("通知事件缺少 eventId 或 username");
    }
    mapper.insertIfAbsent(event.eventId(), event.username(), limit(event.title(), 160),
        limit(event.message(), 1000), limit(event.link(), 500));
    NotificationVo saved = mapper.findByEventId(event.eventId(), event.username());
    if (saved == null) throw new IllegalStateException("通知持久化后无法读取记录");
    return saved;
  }

  public PageResult<NotificationVo> page(String username, int page, int size) {
    PageQuery query = PageQuery.of(page, size);
    int safeSize = Math.min(query.size(), 50);
    long offset = (long) (query.page() - 1) * safeSize;
    List<NotificationVo> items = mapper.findPage(username, safeSize, offset);
    return PageResult.of(items, mapper.countByUser(username), query.page(), safeSize);
  }

  public void markRead(String username, long id) {
    mapper.markRead(username, id);
  }

  public void markAllRead(String username) {
    mapper.markAllRead(username);
  }

  public void delete(String username, long id) {
    mapper.deleteByUser(username, id);
  }

  public void deleteAll(String username) {
    mapper.deleteAllByUser(username);
  }

  private String limit(String value, int maxLength) {
    if (value == null) return "";
    return value.substring(0, Math.min(value.length(), maxLength));
  }
}
