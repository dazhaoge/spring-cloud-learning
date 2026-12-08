package com.learning.cloud.controller;

import com.learning.cloud.dto.ChatEditDto;
import com.learning.cloud.dto.ChatSendDto;
import com.learning.cloud.service.AiChatService;
import com.learning.cloud.vo.ChatMessageVo;
import com.learning.cloud.vo.ConversationVo;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 只负责 HTTP 参数校验与路由编排；会话和模型流程在 Service 中。 */
@RestController
@RequestMapping("/api/ai")
@PreAuthorize("hasAuthority('ai:chat')")
public class AiChatController {
  private final AiChatService service;
  private final TaskExecutor streamExecutor;
  public AiChatController(AiChatService service,
      @Qualifier("aiStreamExecutor") TaskExecutor streamExecutor) {
    this.service = service;
    this.streamExecutor = streamExecutor;
  }

  @GetMapping("/conversations")
  public List<ConversationVo> conversations(Principal principal) { return service.list(principal.getName()); }

  @GetMapping("/conversations/{conversationId}/branches")
  public List<Map<String, Object>> branches(Principal principal, @PathVariable String conversationId) {
    return service.listBranches(principal.getName(), conversationId);
  }

  @GetMapping("/conversations/{conversationId}/messages")
  public List<ChatMessageVo> messages(Principal principal, @PathVariable String conversationId,
      @RequestParam String branchId) {
    return service.messages(principal.getName(), conversationId, branchId);
  }

  @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter stream(Principal principal, @Valid @RequestBody ChatSendDto request) {
    return submit(emitter -> service.stream(principal.getName(), request, emitter));
  }

  @PostMapping(value = "/chat/edit/{messageId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter edit(Principal principal, @PathVariable String messageId, @Valid @RequestBody ChatEditDto request) {
    return submit(emitter -> service.edit(principal.getName(), messageId, request.prompt(), emitter));
  }

  @PostMapping(value = "/chat/continue/{messageId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter continueAnswer(Principal principal, @PathVariable String messageId) {
    return submit(emitter -> service.continueMessage(principal.getName(), messageId, emitter));
  }

  @PostMapping("/chat/stop/{messageId}")
  public Map<String, Boolean> stop(Principal principal, @PathVariable String messageId) {
    return Map.of("stopped", service.stop(principal.getName(), messageId));
  }

  // Streaming can legitimately take longer than a fixed HTTP timeout. The browser's Stop
  // action aborts this response explicitly; don't convert a long answer into a false stop.
  private SseEmitter createEmitter() { return new SseEmitter(0L); }

  private SseEmitter submit(java.util.function.Consumer<SseEmitter> action) {
    SseEmitter emitter = createEmitter();
    try {
      streamExecutor.execute(() -> {
        try {
          action.accept(emitter);
        } catch (Exception error) {
          try {
            emitter.send(SseEmitter.event().name("error")
                .data(Map.of("message", error.getMessage() == null ? "AI 请求失败" : error.getMessage())));
            emitter.complete();
          } catch (Exception sendError) {
            emitter.completeWithError(sendError);
          }
        }
      });
    } catch (RejectedExecutionException error) {
      try {
        emitter.send(SseEmitter.event().name("error").data(Map.of("message", "AI 服务暂时无法开始新的生成")));
      } catch (Exception ignored) {
        // The response may already be disconnected; completing it still releases the servlet resources.
      }
      emitter.complete();
    }
    return emitter;
  }
}
