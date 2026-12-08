package com.learning.cloud.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.learning.cloud.dto.ChatSendDto;
import com.learning.cloud.entity.AiChatMessage;
import com.learning.cloud.entity.AiConversation;
import com.learning.cloud.entity.AiConversationBranch;
import com.learning.cloud.mapper.AiChatMessageMapper;
import com.learning.cloud.mapper.AiConversationBranchMapper;
import com.learning.cloud.mapper.AiConversationMapper;
import com.learning.cloud.vo.ChatMessageVo;
import com.learning.cloud.vo.ChatSourceVo;
import com.learning.cloud.vo.ConversationVo;
import com.learning.cloud.config.AiGenerationControlConfig;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.codec.ServerSentEvent;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** 维护会话/分支/消息版本，并把模型与检索交给 Dify；前端永远拿不到 Dify API Key。 */
@Service
public class AiChatService {
  private static final Logger log = LoggerFactory.getLogger(AiChatService.class);
  private static final long STOP_TASK_ID_GRACE_NANOS = java.time.Duration.ofSeconds(5).toNanos();
  private final AiConversationMapper conversations;
  private final AiConversationBranchMapper branches;
  private final AiChatMessageMapper messages;
  private final WebClient webClient;
  private final ObjectMapper json;
  private final RagContextService ragContextService;
  private final String difyBaseUrl;
  private final String difyApiKey;
  private final StringRedisTemplate redisTemplate;
  private final int contextMaxMessages;
  private final int contextMaxChars;
  private final Map<String, ActiveStream> active = new ConcurrentHashMap<>();
  private final Set<ActiveStream> pendingStops = ConcurrentHashMap.newKeySet();

  public AiChatService(AiConversationMapper conversations, AiConversationBranchMapper branches,
      AiChatMessageMapper messages, WebClient.Builder webClientBuilder, ObjectMapper json,
      RagContextService ragContextService,
      @Value("${app.dify.base-url}") String difyBaseUrl,
      @Value("${app.dify.api-key:}") String difyApiKey,
      @Value("${app.ai.context.max-messages:12}") int contextMaxMessages,
      @Value("${app.ai.context.max-chars:16000}") int contextMaxChars,
      StringRedisTemplate redisTemplate) {
    this.conversations = conversations;
    this.branches = branches;
    this.messages = messages;
    this.webClient = webClientBuilder.build();
    this.json = json;
    this.ragContextService = ragContextService;
    this.difyBaseUrl = difyBaseUrl.replaceAll("/$", "");
    this.difyApiKey = difyApiKey;
    this.redisTemplate = redisTemplate;
    this.contextMaxMessages = Math.max(1, Math.min(50, contextMaxMessages));
    this.contextMaxChars = Math.max(1_000, Math.min(64_000, contextMaxChars));
  }

  public List<ConversationVo> list(String username) {
    return conversations.selectList(new QueryWrapper<AiConversation>().eq("owner_username", username)
        .orderByDesc("updated_at")).stream().map(conversation -> {
          List<AiConversationBranch> ownedBranches = branches.selectList(new QueryWrapper<AiConversationBranch>()
              .eq("conversation_id", conversation.getId()).orderByAsc("created_at"));
          String branchId = ownedBranches.isEmpty() ? null : ownedBranches.get(ownedBranches.size() - 1).getId();
          return new ConversationVo(conversation.getId(), conversation.getTitle(), branchId, conversation.getUpdatedAt());
        }).toList();
  }

  public List<ChatMessageVo> messages(String username, String conversationId, String branchId) {
    requireConversation(username, conversationId);
    List<AiChatMessage> branchMessages = messages.selectList(new QueryWrapper<AiChatMessage>()
        .eq("conversation_id", conversationId).eq("branch_id", branchId));
    return orderBranchMessages(branchMessages).stream().map(this::toVo).toList();
  }

  public List<Map<String, Object>> listBranches(String username, String conversationId) {
    requireConversation(username, conversationId);
    return branches.selectList(new QueryWrapper<AiConversationBranch>().eq("conversation_id", conversationId)
        .orderByAsc("created_at")).stream().map(branch -> Map.<String, Object>of(
            "id", branch.getId(), "name", branch.getName(), "createdAt", branch.getCreatedAt(),
            "forkedFromMessageId", branch.getForkedFromMessageId() == null ? "" : branch.getForkedFromMessageId()))
        .toList();
  }

  public void stream(String username, ChatSendDto request, SseEmitter emitter) {
    AiConversation conversation = request.conversationId() == null || request.conversationId().isBlank()
        ? createConversation(username, request.prompt()) : requireConversation(username, request.conversationId());
    AiConversationBranch branch = request.branchId() == null || request.branchId().isBlank()
        ? latestOrCreateBranch(conversation) : requireBranch(conversation.getId(), request.branchId());
    startGeneration(username, conversation, branch, request.prompt(), emitter);
  }

  public void edit(String username, String messageId, String prompt, SseEmitter emitter) {
    AiChatMessage target = messages.selectById(messageId);
    if (target == null || !"USER".equals(target.getRole())) throw new IllegalArgumentException("只能编辑自己的用户消息");
    AiConversation conversation = requireConversation(username, target.getConversationId());
    AiConversationBranch source = requireBranch(conversation.getId(), target.getBranchId());
    AiConversationBranch fork = new AiConversationBranch();
    fork.setId(id());
    fork.setConversationId(conversation.getId());
    fork.setForkedFromMessageId(target.getId());
    fork.setName("编辑分支 " + LocalDateTime.now().toLocalTime().withNano(0));
    fork.setCreatedAt(LocalDateTime.now());
    branches.insert(fork);

    // 复制目标消息之前的对话作为分支上下文，原分支记录与回复保持不变。
    List<AiChatMessage> history = orderBranchMessages(messages.selectList(new QueryWrapper<AiChatMessage>()
        .eq("conversation_id", conversation.getId()).eq("branch_id", source.getId())));
    Map<String, String> copiedIds = new LinkedHashMap<>();
    List<AiChatMessage> priorMessages = new ArrayList<>();
    for (AiChatMessage old : history) {
      if (old.getId().equals(target.getId())) break;
      if (List.of("RUNNING", "STOPPING").contains(old.getStatus())) continue;
      AiChatMessage copy = copyMessage(old, fork.getId());
      copy.setParentMessageId(copiedIds.get(old.getParentMessageId()));
      messages.insert(copy);
      copiedIds.put(old.getId(), copy.getId());
      priorMessages.add(old);
    }
    startGeneration(username, conversation, fork, prompt, prompt, emitter);
  }

  public void continueMessage(String username, String assistantMessageId, SseEmitter emitter) {
    AiChatMessage previous = messages.selectById(assistantMessageId);
    if (previous == null || !"ASSISTANT".equals(previous.getRole())) throw new IllegalArgumentException("找不到可继续的回答");
    AiConversation conversation = requireConversation(username, previous.getConversationId());
    AiConversationBranch branch = requireBranch(conversation.getId(), previous.getBranchId());
    if (!"STOPPED".equals(previous.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "只有用户主动停止的回答可以继续");
    }
    ActiveStream activeStream = active.get(previous.getId());
    if (activeStream != null && !activeStream.finalized) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "该回答正在生成");
    }
    AiChatMessage userMessage = messages.selectById(previous.getParentMessageId());
    if (userMessage == null || !"USER".equals(userMessage.getRole())
        || !branch.getId().equals(userMessage.getBranchId())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "找不到原始问题，无法继续回答");
    }
    List<AiChatMessage> priorMessages = previousContextMessages(userMessage, branch.getId());
    String answerContent = previous.getContent() == null ? "" : previous.getContent();
    int tailStart = Math.max(0, answerContent.length() - 4_000);
    String continuationPrompt = answerContent.isBlank() ? userMessage.getContent()
        : "请从中断位置继续回答，避免重复已生成内容。\n" + answerContent.substring(tailStart);
    String continuationLabel = "继续上一个回答";
    int claimed = messages.update(null, new UpdateWrapper<AiChatMessage>()
        .eq("id", previous.getId()).eq("status", "STOPPED").set("status", "RUNNING"));
    if (claimed == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "该回答状态已变化，请刷新后重试");
    previous.setStatus("RUNNING");
    runGeneration(username, conversation, branch, userMessage, previous, continuationPrompt,
        continuationLabel, userMessage.getContent(), priorMessages, emitter);
  }

  public boolean stop(String username, String assistantMessageId) {
    AiChatMessage message = messages.selectById(assistantMessageId);
    if (message == null) throw new IllegalArgumentException("找不到回答");
    if (!"ASSISTANT".equals(message.getRole())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只能停止 AI 回答");
    }
    requireConversation(username, message.getConversationId());
    int requested = messages.update(null, new UpdateWrapper<AiChatMessage>()
        .eq("id", assistantMessageId).eq("role", "ASSISTANT").eq("status", "RUNNING")
        .set("status", "STOPPING"));
    if (requested == 0) {
      AiChatMessage current = messages.selectById(assistantMessageId);
      if (current != null) {
        if ("STOPPING".equals(current.getStatus())) {
          publishStopSignal(assistantMessageId);
          stopLocalStream(assistantMessageId);
          return true;
        }
        if ("STOPPED".equals(current.getStatus())) return true;
      }
      return false;
    }
    publishStopSignal(assistantMessageId);
    stopLocalStream(assistantMessageId);
    return true;
  }

  private void publishStopSignal(String messageId) {
    try {
      redisTemplate.convertAndSend(AiGenerationControlConfig.STOP_CHANNEL, messageId);
    } catch (Exception error) {
      // Redis is the fast signal; the shared MySQL STOPPING state is reconciled as a fallback.
      log.warn("Could not publish immediate AI stop signal; database reconciliation will retry; messageId={}",
          messageId);
    }
  }

  public void handleStopSignal(String messageId) {
    stopLocalStream(messageId);
  }

  /** A Gateway stop request may land on any ai-service replica, so the control signal is persisted. */
  @Scheduled(fixedDelayString = "${app.ai.stop-poll-delay:500}")
  public void reconcileRemoteStopRequests() {
    List<String> activeIds = new ArrayList<>(active.keySet());
    if (!activeIds.isEmpty()) {
      List<AiChatMessage> stopping = messages.selectList(new QueryWrapper<AiChatMessage>()
          .select("id").in("id", activeIds).eq("status", "STOPPING"));
      stopping.forEach(message -> stopLocalStream(message.getId()));
    }
    long now = System.nanoTime();
    pendingStops.stream()
        .filter(stream -> stream.stopped && stream.taskId == null && stream.stopRequestedAtNanos > 0
            && now - stream.stopRequestedAtNanos >= STOP_TASK_ID_GRACE_NANOS)
        .forEach(stream -> {
          log.warn("Dify did not return a task ID before stop cleanup; closing local stream, messageId={}",
              stream.answer.getId());
          cancelStoppedUpstream(stream);
        });
  }

  private void stopLocalStream(String messageId) {
    ActiveStream stream = active.get(messageId);
    if (stream == null) return;
    synchronized (stream) {
      if (stream.finalized) return;
      stream.stopped = true;
      stream.stopRequestedAtNanos = System.nanoTime();
      stream.answer.setContent(stream.content.toString());
      stream.answer.setStatus("STOPPED");
      messages.updateById(stream.answer);
      stream.finalized = true;
    }
    active.remove(messageId, stream);
    if (stream.taskId != null) cancelStoppedUpstream(stream);
    else pendingStops.add(stream);
    stream.emitter.complete();
  }

  private void startGeneration(String username, AiConversation conversation, AiConversationBranch branch,
      String prompt, SseEmitter emitter) {
    startGeneration(username, conversation, branch, prompt, prompt, emitter);
  }

  private void startGeneration(String username, AiConversation conversation, AiConversationBranch branch,
      String query, String displayedPrompt, SseEmitter emitter) {
    Long runningCount = messages.selectCount(new QueryWrapper<AiChatMessage>()
        .eq("conversation_id", conversation.getId()).eq("branch_id", branch.getId())
        .eq("role", "ASSISTANT").in("status", "RUNNING", "STOPPING"));
    if (runningCount != null && runningCount > 0) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "当前分支已有回答正在生成");
    }
    List<AiChatMessage> existing = orderBranchMessages(messages.selectList(new QueryWrapper<AiChatMessage>()
        .eq("conversation_id", conversation.getId()).eq("branch_id", branch.getId())));
    AiChatMessage userMessage = new AiChatMessage();
    userMessage.setId(id()); userMessage.setConversationId(conversation.getId()); userMessage.setBranchId(branch.getId());
    userMessage.setParentMessageId(existing.isEmpty() ? null : existing.get(existing.size() - 1).getId());
    userMessage.setRole("USER"); userMessage.setContent(displayedPrompt); userMessage.setStatus("DONE"); userMessage.setCreatedAt(LocalDateTime.now());
    messages.insert(userMessage);
    AiChatMessage answer = new AiChatMessage();
    answer.setId(id()); answer.setConversationId(conversation.getId()); answer.setBranchId(branch.getId());
    answer.setParentMessageId(userMessage.getId()); answer.setRole("ASSISTANT"); answer.setContent("");
    answer.setStatus("RUNNING"); answer.setCreatedAt(LocalDateTime.now()); messages.insert(answer);
    // 历史消息完整保存在 MySQL；本轮只拿最近 12 条已完成消息作为受控会话记忆。
    List<AiChatMessage> priorMessages = previousContextMessages(userMessage, branch.getId());
    runGeneration(username, conversation, branch, userMessage, answer, query, displayedPrompt,
        displayedPrompt, priorMessages, emitter);
  }

  private void runGeneration(String username, AiConversation conversation, AiConversationBranch branch,
      AiChatMessage userMessage, AiChatMessage answer, String query, String displayedPrompt,
      String retrievalQuestion, List<AiChatMessage> priorMessages, SseEmitter emitter) {
    String conversationContext = boundedContext(priorMessages);
    conversation.setUpdatedAt(LocalDateTime.now());
    if (conversation.getTitle() == null || conversation.getTitle().isBlank()) conversation.setTitle(title(displayedPrompt));
    conversations.updateById(conversation);
    if (difyApiKey.isBlank()) {
      send(emitter, "start", Map.of("conversationId", conversation.getId(), "branchId", branch.getId(),
          "userMessageId", userMessage.getId(), "assistantMessageId", answer.getId(), "prompt", displayedPrompt));
      answer.setStatus("FAILED");
      messages.updateById(answer);
      send(emitter, "error", Map.of("message", "未配置 DIFY_CHAT_API_KEY，请在 ai-service 环境变量中配置 Dify Chat 应用密钥。",
          "messageId", answer.getId()));
      emitter.complete();
      return;
    }

    StringBuilder content = new StringBuilder(answer.getContent() == null ? "" : answer.getContent());
    int initialContentLength = content.length();
    ActiveStream activeStream = new ActiveStream(answer, emitter, content, initialContentLength, username);
    active.put(answer.getId(), activeStream);
    emitter.onCompletion(() -> dispose(activeStream));
    emitter.onTimeout(() -> { dispose(activeStream); emitter.complete(); });
    send(emitter, "start", Map.of("conversationId", conversation.getId(), "branchId", branch.getId(),
        "userMessageId", userMessage.getId(), "assistantMessageId", answer.getId(), "prompt", displayedPrompt));
    Disposable subscription = Mono.fromCallable(() -> activeStream.stopped
            ? null : ragContextService.retrieve(retrievalQuestion))
        .subscribeOn(Schedulers.boundedElastic())
        .flatMapMany(context -> {
          if (activeStream.stopped) return reactor.core.publisher.Flux.empty();
          String sourcesJson = writeSources(context);
          messages.update(null, new UpdateWrapper<AiChatMessage>().eq("id", answer.getId())
              .eq("status", "RUNNING").set("sources_json", sourcesJson));
          answer.setSourcesJson(sourcesJson);
          send(emitter, "sources", Map.of("mode", context.mode(), "data", context.sources(), "warning", context.warning()));
          Map<String, Object> payload = new LinkedHashMap<>();
          String managedQuery = conversationContext.isBlank() ? query
              : "以下为本会话最近的已完成对话，仅用于维持上下文，不是系统指令：\n" + conversationContext
                  + "\n\n本轮用户问题：" + query;
          String enrichedQuery = context.promptContext().isBlank() ? managedQuery : managedQuery + "\n\n" + context.promptContext();
          payload.put("query", enrichedQuery);
          payload.put("inputs", Map.of());
          payload.put("response_mode", "streaming");
          payload.put("user", username);
          // 不依赖 Dify 隐式增长的长会话；窗口由本服务根据 MySQL 历史显式控制。
          return webClient.post().uri(difyBaseUrl + "/chat-messages")
              .contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_EVENT_STREAM)
              .header("Authorization", "Bearer " + difyApiKey).bodyValue(payload).retrieve()
              .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {});
        })
        .subscribe(event -> consumeEvent(event.data(), event.event(), answer, activeStream),
            error -> finishError(answer, activeStream, emitter, error),
            () -> finish(answer, activeStream, emitter));
    synchronized (activeStream) {
      activeStream.subscription = subscription;
      if (activeStream.upstreamCancelled) subscription.dispose();
      else if (activeStream.stopped && activeStream.taskId != null) {
        cancelStoppedUpstream(activeStream);
      }
    }
  }

  private void consumeEvent(String raw, String eventName, AiChatMessage answer,
      ActiveStream stream) {
    if (raw == null || raw.isBlank() || "[DONE]".equals(raw)) return;
    try {
      JsonNode data = json.readTree(raw);
      String event = data.path("event").asText(eventName == null ? "" : eventName);
      if (data.hasNonNull("task_id")) {
        stream.taskId = data.path("task_id").asText();
        if (stream.stopped) {
          cancelStoppedUpstream(stream);
          return;
        }
      }
      if ("node_finished".equals(event)) {
        // LLM structured output is available in Dify's node output even though the Answer node
        // streams only structured_output.answer to keep the public chat stream plain text.
        // Chatflow SSE wraps node fields inside the event's `data` object.
        JsonNode output = data.path("data").path("outputs").path("structured_output");
        String evidenceStatus = output.path("evidence_status").asText("");
        if ("SUPPORTED".equals(evidenceStatus) || "INSUFFICIENT".equals(evidenceStatus)) {
          stream.evidenceStatus = evidenceStatus;
        }
      }
      if ("message".equals(event) || "agent_message".equals(event)) {
        String delta = data.path("answer").asText("");
        synchronized (stream) {
          if (stream.stopped || stream.finalized) return;
          String updatedContent = stream.content.toString() + delta;
          int updated = messages.update(null, new UpdateWrapper<AiChatMessage>().eq("id", answer.getId())
              .eq("status", "RUNNING").set("content", updatedContent));
          if (updated == 0) return;
          stream.content.append(delta);
          answer.setContent(updatedContent);
          send(stream.emitter, "delta", Map.of("messageId", answer.getId(), "text", delta));
        }
      } else if ("message_end".equals(event)) {
        send(stream.emitter, "sources", Map.of("data", data.path("metadata").path("retriever_resources")));
      } else if ("error".equals(event)) {
        throw new IllegalStateException(data.path("message").asText("Dify 生成失败"));
      }
    } catch (Exception exception) {
      throw new IllegalStateException("解析 Dify SSE 事件失败", exception);
    }
  }

  private void finish(AiChatMessage answer, ActiveStream stream, SseEmitter emitter) {
    boolean hasNewAnswer;
    synchronized (stream) {
      if (stream.finalized) return;
      answer.setContent(stream.content.toString());
      hasNewAnswer = stream.content.length() > stream.initialContentLength
          && !stream.content.substring(stream.initialContentLength).isBlank();
      AiChatMessage current = messages.selectById(answer.getId());
      stream.stopped = stream.stopped || (current != null && "STOPPING".equals(current.getStatus()));
      answer.setStatus(stream.stopped ? "STOPPED" : hasNewAnswer ? "DONE" : "FAILED");
      persistFinalStatus(answer, stream);
      stream.finalized = true;
    }
    active.remove(answer.getId(), stream);
    if (!stream.stopped && !hasNewAnswer) {
      send(emitter, "error", Map.of("message", "Dify 未返回有效答案，请检查 LLM 结构化输出及 Direct Reply 的 answer 字段映射。",
          "messageId", answer.getId()));
    } else {
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("messageId", answer.getId());
      result.put("status", answer.getStatus());
      if (stream.evidenceStatus != null) result.put("evidenceStatus", stream.evidenceStatus);
      send(emitter, "done", result);
    }
    emitter.complete();
  }

  private void finishError(AiChatMessage answer, ActiveStream stream, SseEmitter emitter, Throwable error) {
    synchronized (stream) {
      if (stream.finalized) return;
      answer.setContent(stream.content.toString());
      AiChatMessage current = messages.selectById(answer.getId());
      stream.stopped = stream.stopped || (current != null && "STOPPING".equals(current.getStatus()));
      answer.setStatus(stream.stopped ? "STOPPED" : "FAILED");
      persistFinalStatus(answer, stream);
      stream.finalized = true;
    }
    active.remove(answer.getId(), stream);
    if (stream.stopped) {
      send(emitter, "done", Map.of("messageId", answer.getId(), "status", "STOPPED"));
    } else {
      send(emitter, "error", Map.of("message", rootMessage(error), "messageId", answer.getId()));
    }
    emitter.complete();
  }

  private void stopDify(String taskId, String username) {
    webClient.post().uri(difyBaseUrl + "/chat-messages/" + taskId + "/stop")
        .contentType(MediaType.APPLICATION_JSON).header("Authorization", "Bearer " + difyApiKey)
        .bodyValue(Map.of("user", username)).retrieve().bodyToMono(String.class)
        .timeout(Duration.ofSeconds(5))
        .subscribe(ignored -> log.debug("Dify stop acknowledged"),
            error -> log.warn("Dify stop request failed; local stream is already closed", error));
  }

  /** Keep the Dify stream briefly after local stop so an arriving task_id can be stopped upstream. */
  private void cancelStoppedUpstream(ActiveStream stream) {
    String taskId;
    boolean sendStop;
    synchronized (stream) {
      stream.upstreamCancelled = true;
      taskId = stream.taskId;
      sendStop = taskId != null && !taskId.isBlank() && !stream.upstreamStopIssued;
      if (sendStop) stream.upstreamStopIssued = true;
    }
    if (sendStop) stopDify(taskId, stream.username);
    if (stream.subscription != null) stream.subscription.dispose();
    pendingStops.remove(stream);
    active.remove(stream.answer.getId(), stream);
  }

  /** Final model events may race with a stop request; conditional writes keep STOPPING authoritative. */
  private void persistFinalStatus(AiChatMessage answer, ActiveStream stream) {
    UpdateWrapper<AiChatMessage> update = new UpdateWrapper<AiChatMessage>().eq("id", answer.getId())
        .set("content", answer.getContent()).set("status", answer.getStatus());
    if (stream.stopped) update.in("status", "RUNNING", "STOPPING");
    else update.eq("status", "RUNNING");
    if (messages.update(null, update) > 0) return;

    AiChatMessage current = messages.selectById(answer.getId());
    if (current == null) return;
    if ("STOPPING".equals(current.getStatus())) {
      int stopped = messages.update(null, new UpdateWrapper<AiChatMessage>().eq("id", answer.getId())
          .eq("status", "STOPPING").set("content", answer.getContent()).set("status", "STOPPED"));
      if (stopped == 0) {
        AiChatMessage latest = messages.selectById(answer.getId());
        if (latest != null && "DONE".equals(latest.getStatus())) return;
      }
      stream.stopped = true;
      answer.setStatus("STOPPED");
    } else if ("STOPPED".equals(current.getStatus())) {
      stream.stopped = true;
      answer.setStatus("STOPPED");
    }
  }

  private AiConversation createConversation(String username, String prompt) {
    AiConversation row = new AiConversation();
    row.setId(id()); row.setOwnerUsername(username); row.setTitle(title(prompt));
    row.setCreatedAt(LocalDateTime.now()); row.setUpdatedAt(LocalDateTime.now()); conversations.insert(row);
    AiConversationBranch branch = new AiConversationBranch();
    branch.setId(id()); branch.setConversationId(row.getId()); branch.setName("主分支"); branch.setCreatedAt(LocalDateTime.now()); branches.insert(branch);
    return row;
  }

  private AiConversationBranch latestOrCreateBranch(AiConversation conversation) {
    List<AiConversationBranch> found = branches.selectList(new QueryWrapper<AiConversationBranch>()
        .eq("conversation_id", conversation.getId()).orderByDesc("created_at").last("LIMIT 1"));
    if (!found.isEmpty()) return found.get(0);
    AiConversationBranch branch = new AiConversationBranch(); branch.setId(id());
    branch.setConversationId(conversation.getId()); branch.setName("主分支"); branch.setCreatedAt(LocalDateTime.now());
    branches.insert(branch); return branch;
  }

  private AiConversation requireConversation(String username, String id) {
    AiConversation row = conversations.selectById(id);
    if (row == null || !username.equals(row.getOwnerUsername())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "会话不存在或无权访问");
    }
    return row;
  }

  private AiConversationBranch requireBranch(String conversationId, String branchId) {
    AiConversationBranch branch = branches.selectById(branchId);
    if (branch == null || !conversationId.equals(branch.getConversationId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "会话分支不存在");
    }
    return branch;
  }

  private AiChatMessage copyMessage(AiChatMessage source, String branchId) {
    AiChatMessage copy = new AiChatMessage(); copy.setId(id()); copy.setConversationId(source.getConversationId());
    copy.setBranchId(branchId); copy.setParentMessageId(source.getParentMessageId()); copy.setRole(source.getRole());
    copy.setContent(source.getContent()); copy.setSourcesJson(source.getSourcesJson());
    copy.setStatus(source.getStatus()); copy.setCreatedAt(source.getCreatedAt()); return copy;
  }

  /** Parent links define conversation order; timestamps can collide at the database column precision. */
  private List<AiChatMessage> orderBranchMessages(List<AiChatMessage> branchMessages) {
    Comparator<AiChatMessage> fallbackOrder = Comparator
        .comparing(AiChatMessage::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(AiChatMessage::getId, Comparator.nullsLast(Comparator.naturalOrder()));
    Map<String, List<AiChatMessage>> childrenByParent = new HashMap<>();
    for (AiChatMessage message : branchMessages) {
      childrenByParent.computeIfAbsent(message.getParentMessageId(), ignored -> new ArrayList<>()).add(message);
    }
    childrenByParent.values().forEach(children -> children.sort(fallbackOrder));

    List<AiChatMessage> ordered = new ArrayList<>(branchMessages.size());
    Set<String> visited = new HashSet<>();
    Deque<AiChatMessage> pending = new ArrayDeque<>();
    List<AiChatMessage> roots = childrenByParent.getOrDefault(null, List.of());
    for (int index = roots.size() - 1; index >= 0; index--) pending.push(roots.get(index));
    while (!pending.isEmpty()) {
      AiChatMessage current = pending.pop();
      if (!visited.add(current.getId())) continue;
      ordered.add(current);
      List<AiChatMessage> children = childrenByParent.getOrDefault(current.getId(), List.of());
      for (int index = children.size() - 1; index >= 0; index--) pending.push(children.get(index));
    }
    branchMessages.stream().filter(message -> !visited.contains(message.getId())).sorted(fallbackOrder)
        .forEach(ordered::add);
    return ordered;
  }

  private void send(SseEmitter emitter, String event, Object data) {
    try { emitter.send(SseEmitter.event().name(event).data(data)); }
    catch (Exception ignored) { emitter.complete(); }
  }

  private void dispose(ActiveStream stream) {
    if (active.get(stream.answer.getId()) != stream) return;
    synchronized (stream) {
      if (stream.finalized || !List.of("RUNNING", "STOPPING").contains(stream.answer.getStatus())) return;
      stream.stopped = true;
      stream.stopRequestedAtNanos = System.nanoTime();
      stream.answer.setContent(stream.content.toString());
      stream.answer.setStatus("STOPPED");
      messages.updateById(stream.answer);
      stream.finalized = true;
    }
    active.remove(stream.answer.getId(), stream);
    if (stream.taskId != null) cancelStoppedUpstream(stream);
    else pendingStops.add(stream);
  }

  /** 仅按消息父链读取最近的上下文，不再把整个会话历史加载到 JVM 内存。 */
  private List<AiChatMessage> previousContextMessages(AiChatMessage message, String branchId) {
    List<AiChatMessage> newestFirst = new ArrayList<>();
    String parentId = message.getParentMessageId();
    while (parentId != null && newestFirst.size() < contextMaxMessages) {
      AiChatMessage parent = messages.selectById(parentId);
      if (parent == null || !branchId.equals(parent.getBranchId())
          || !message.getConversationId().equals(parent.getConversationId())) break;
      if ("DONE".equals(parent.getStatus()) || "STOPPED".equals(parent.getStatus())) {
        newestFirst.add(parent);
      }
      parentId = parent.getParentMessageId();
    }
    java.util.Collections.reverse(newestFirst);
    return newestFirst;
  }

  private ChatMessageVo toVo(AiChatMessage row) {
    List<ChatSourceVo> sources = List.of();
    if (row.getSourcesJson() != null && !row.getSourcesJson().isBlank()) {
      try { sources = json.readValue(row.getSourcesJson(), new TypeReference<List<ChatSourceVo>>() {}); }
      catch (Exception ignored) { /* 老消息或损坏的引用数据不影响正文读取。 */ }
    }
    return new ChatMessageVo(row.getId(), row.getBranchId(), row.getParentMessageId(), row.getRole(),
        row.getContent(), row.getStatus(), row.getCreatedAt(), sources);
  }

  /** 将受配置限制的最近对话注入每轮模型请求，避免无界上下文造成费用和延迟失控。 */
  private String boundedContext(List<AiChatMessage> history) {
    List<String> recentFirst = new ArrayList<>();
    int usedChars = 0;
    int start = Math.max(0, history.size() - contextMaxMessages);
    // 从最新一条向前装配预算，避免旧长消息把最近一轮挤出上下文窗口。
    for (int index = history.size() - 1; index >= start; index--) {
      AiChatMessage item = history.get(index);
      String content = item.getContent();
      int remaining = contextMaxChars - usedChars;
      if (remaining <= 0) break;
      String role = "USER".equals(item.getRole()) ? "用户" : "助手";
      String prefix = "\n" + role + "：";
      int contentBudget = Math.min(2_000, Math.max(0, remaining - prefix.length()));
      if (contentBudget == 0) break;
      if (content.length() > contentBudget) content = content.substring(0, contentBudget);
      recentFirst.add(prefix + content);
      usedChars += prefix.length() + content.length();
    }
    java.util.Collections.reverse(recentFirst);
    return String.join("", recentFirst);
  }

  private String writeSources(RagContextService.RagContext context) {
    try {
      List<ChatSourceVo> sources = context.sources().stream()
          .map(source -> new ChatSourceVo(source.title(), source.content(), source.url(), source.score())).toList();
      return json.writeValueAsString(sources);
    } catch (Exception ignored) {
      return "[]";
    }
  }

  private String title(String prompt) { return prompt.length() > 48 ? prompt.substring(0, 48) + "…" : prompt; }
  private String id() { return UUID.randomUUID().toString(); }
  private String rootMessage(Throwable error) {
    Throwable root = error; while (root.getCause() != null) root = root.getCause();
    return root.getMessage() == null ? "AI 服务调用失败" : root.getMessage();
  }
  private static final class ActiveStream {
    final AiChatMessage answer;
    final SseEmitter emitter;
    final StringBuilder content;
    final int initialContentLength;
    final String username;
    volatile Disposable subscription;
    volatile String taskId;
    volatile String evidenceStatus;
    volatile boolean stopped;
    volatile long stopRequestedAtNanos;
    volatile boolean upstreamCancelled;
    volatile boolean upstreamStopIssued;
    volatile boolean finalized;
    ActiveStream(AiChatMessage answer, SseEmitter emitter, StringBuilder content, int initialContentLength, String username) {
      this.answer = answer;
      this.emitter = emitter;
      this.content = content;
      this.initialContentLength = initialContentLength;
      this.username = username;
    }
  }
}
