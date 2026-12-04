package com.learning.cloud.controller;

import com.learning.cloud.dto.SeckillRequestDto;
import com.learning.cloud.service.SeckillService;
import com.learning.cloud.vo.SeckillResultVo;
import com.learning.cloud.vo.SeckillActivityVo;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controller 仅接收 DTO，并从 Spring Security 中读取已认证用户，不信任客户端传入的用户名。 */
@RestController
@RequestMapping("/api/seckill")
public class SeckillController {
  private final SeckillService seckill;
  public SeckillController(SeckillService seckill) { this.seckill = seckill; }

  @GetMapping("/{activityId}")
  public SeckillActivityVo getActivity(@PathVariable long activityId) {
    return new SeckillActivityVo(activityId, "Redis 高并发学习秒杀",
        seckill.remainingStock(activityId), seckill.confirmedStock(activityId));
  }

  @PostMapping("/{activityId}/orders")
  public SeckillResultVo participate(@PathVariable long activityId,
      @Valid @RequestBody SeckillRequestDto request, Authentication authentication) {
    if (request.activityId() != activityId) throw new IllegalArgumentException("活动 ID 不匹配");
    return seckill.participate(activityId, authentication.getName());
  }

  @GetMapping("/orders/{orderId}")
  public SeckillOrderStatusVo getOrder(@PathVariable long orderId, Authentication authentication) {
    var order = seckill.getOrder(orderId, authentication.getName());
    return new SeckillOrderStatusVo(order.getId(), order.getActivityId(), order.getStatus(), order.getCreatedAt());
  }
}
