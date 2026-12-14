package com.learning.cloud.controller;

import com.learning.cloud.api.ApiResponse;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.service.NotificationService;
import com.learning.cloud.service.WebSocketTicketService;
import com.learning.cloud.vo.NotificationVo;
import com.learning.cloud.vo.WebSocketTicketVo;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
  private final NotificationService notifications;
  private final WebSocketTicketService tickets;

  public NotificationController(NotificationService notifications, WebSocketTicketService tickets) {
    this.notifications = notifications;
    this.tickets = tickets;
  }

  @GetMapping
  public ApiResponse<PageResult<NotificationVo>> page(Authentication authentication,
      @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.success(notifications.page(authentication.getName(), page, size));
  }

  @PostMapping("/ws-ticket")
  public ApiResponse<WebSocketTicketVo> createTicket(Authentication authentication) {
    return ApiResponse.success(new WebSocketTicketVo(tickets.issue(authentication.getName()), 30));
  }

  @org.springframework.web.bind.annotation.PutMapping("/{id}/read")
  public ApiResponse<Boolean> markRead(Authentication authentication, @PathVariable long id) {
    notifications.markRead(authentication.getName(), id);
    return ApiResponse.success(true);
  }

  @PostMapping("/read-all")
  public ApiResponse<Boolean> markAllRead(Authentication authentication) {
    notifications.markAllRead(authentication.getName());
    return ApiResponse.success(true);
  }

  @DeleteMapping("/{id}")
  public ApiResponse<Boolean> delete(Authentication authentication, @PathVariable long id) {
    notifications.delete(authentication.getName(), id);
    return ApiResponse.success(true);
  }

  @DeleteMapping
  public ApiResponse<Boolean> deleteAll(Authentication authentication) {
    notifications.deleteAll(authentication.getName());
    return ApiResponse.success(true);
  }
}
