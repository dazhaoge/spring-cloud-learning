package com.learning.cloud.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.config.AiGenerationControlConfig;
import com.learning.cloud.dto.ChatSendDto;
import com.learning.cloud.entity.AiChatMessage;
import com.learning.cloud.entity.AiConversation;
import com.learning.cloud.entity.AiConversationBranch;
import com.learning.cloud.mapper.AiChatMessageMapper;
import com.learning.cloud.mapper.AiConversationBranchMapper;
import com.learning.cloud.mapper.AiConversationMapper;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class AiChatServiceConversationTest {
  @Test
  void appendsNewQuestionToTheParentChainEvenWhenTimestampsTie() {
    AiConversationMapper conversations = mock(AiConversationMapper.class);
    AiConversationBranchMapper branches = mock(AiConversationBranchMapper.class);
    AiChatMessageMapper messages = mock(AiChatMessageMapper.class);
    AiConversation conversation = new AiConversation();
    conversation.setId("conversation-1");
    conversation.setOwnerUsername("learner");
    AiConversationBranch branch = new AiConversationBranch();
    branch.setId("branch-1");
    branch.setConversationId(conversation.getId());
    List<AiChatMessage> history = List.of(
        message("user-1", "branch-1", null, "USER", "第一问", "DONE", 1),
        message("assistant-1", "branch-1", "user-1", "ASSISTANT", "第一答", "DONE", 1),
        message("user-2", "branch-1", "assistant-1", "USER", "第二问", "DONE", 1),
        message("assistant-2", "branch-1", "user-2", "ASSISTANT", "第二答", "DONE", 1));
    List<AiChatMessage> inserted = new ArrayList<>();

    when(conversations.selectById(conversation.getId())).thenReturn(conversation);
    when(branches.selectById(branch.getId())).thenReturn(branch);
    when(messages.selectCount(any(QueryWrapper.class))).thenReturn(0L);
    when(messages.selectList(any(QueryWrapper.class)))
        .thenReturn(List.of(history.get(3), history.get(2), history.get(1), history.get(0)));
    doAnswer(invocation -> {
      inserted.add(invocation.getArgument(0));
      return 1;
    }).when(messages).insert(any(AiChatMessage.class));

    AiChatService service = service(conversations, branches, messages);
    service.stream("learner", new ChatSendDto(conversation.getId(), branch.getId(), "第三问"),
        mock(SseEmitter.class));

    assertEquals(2, inserted.size());
    assertEquals("assistant-2", inserted.get(0).getParentMessageId());
  }

  @Test
  void editingQuestionCreatesNewBranchAndKeepsOriginalMessagesUnchanged() {
    AiConversationMapper conversations = mock(AiConversationMapper.class);
    AiConversationBranchMapper branches = mock(AiConversationBranchMapper.class);
    AiChatMessageMapper messages = mock(AiChatMessageMapper.class);
    AiConversation conversation = new AiConversation();
    conversation.setId("conversation-1");
    conversation.setOwnerUsername("learner");
    conversation.setTitle("原始对话");
    AiConversationBranch source = new AiConversationBranch();
    source.setId("branch-original");
    source.setConversationId(conversation.getId());

    List<AiChatMessage> history = List.of(
        message("user-1", "branch-original", null, "USER", "第一问", "DONE", 1),
        message("assistant-1", "branch-original", "user-1", "ASSISTANT", "第一答", "DONE", 1),
        message("user-2", "branch-original", "assistant-1", "USER", "旧问题", "DONE", 1),
        message("assistant-2", "branch-original", "user-2", "ASSISTANT", "旧回答", "DONE", 1));
    List<AiChatMessage> unorderedHistory = List.of(history.get(3), history.get(2), history.get(1), history.get(0));
    List<AiChatMessage> inserted = new ArrayList<>();
    AtomicInteger listCalls = new AtomicInteger();

    when(conversations.selectById(conversation.getId())).thenReturn(conversation);
    when(branches.selectById(source.getId())).thenReturn(source);
    when(messages.selectById(anyString())).thenAnswer(invocation -> {
      String id = invocation.getArgument(0);
      if ("user-2".equals(id)) return history.get(2);
      return inserted.stream().filter(item -> item.getId().equals(id)).findFirst().orElse(null);
    });
    when(messages.selectCount(any(QueryWrapper.class))).thenReturn(0L);
    when(messages.selectList(any(QueryWrapper.class))).thenAnswer(invocation ->
        listCalls.getAndIncrement() == 0 ? unorderedHistory
            : inserted.size() < 2 ? List.of() : List.of(inserted.get(1), inserted.get(0)));
    doAnswer(invocation -> {
      inserted.add(invocation.getArgument(0));
      return 1;
    }).when(messages).insert(any(AiChatMessage.class));

    AiChatService service = service(conversations, branches, messages);
    service.edit("learner", "user-2", "新问题", mock(SseEmitter.class));

    var branchCaptor = org.mockito.ArgumentCaptor.forClass(AiConversationBranch.class);
    verify(branches).insert(branchCaptor.capture());
    AiConversationBranch fork = branchCaptor.getValue();
    assertEquals("user-2", fork.getForkedFromMessageId());
    assertEquals(4, inserted.size());
    AiChatMessage copiedUser = inserted.get(0);
    AiChatMessage copiedAnswer = inserted.get(1);
    AiChatMessage editedUser = inserted.get(2);
    AiChatMessage editedAnswer = inserted.get(3);
    assertEquals(fork.getId(), copiedUser.getBranchId());
    assertEquals(null, copiedUser.getParentMessageId());
    assertEquals(copiedUser.getId(), copiedAnswer.getParentMessageId());
    assertEquals(copiedAnswer.getId(), editedUser.getParentMessageId());
    assertEquals("新问题", editedUser.getContent());
    assertEquals(editedUser.getId(), editedAnswer.getParentMessageId());
    assertEquals("branch-original", history.get(2).getBranchId());
    verify(messages, never()).updateById(history.get(2));
  }

  @Test
  void failedAnswerCannotBeContinuedAsAUserRetry() {
    AiConversationMapper conversations = mock(AiConversationMapper.class);
    AiConversationBranchMapper branches = mock(AiConversationBranchMapper.class);
    AiChatMessageMapper messages = mock(AiChatMessageMapper.class);
    AiChatMessage failed = message("answer-1", "branch-1", "question-1", "ASSISTANT", "部分回答", "FAILED", 2);
    when(messages.selectById(failed.getId())).thenReturn(failed);

    AiChatService service = service(conversations, branches, messages);

    assertThrows(ResponseStatusException.class,
        () -> service.continueMessage("learner", failed.getId(), mock(SseEmitter.class)));
    verify(messages, never()).update(any(), any());
  }

  @Test
  void conversationContextKeepsRecentTurnsWithinConfiguredCharacterBudget() throws Exception {
    AiChatService service = service(mock(AiConversationMapper.class), mock(AiConversationBranchMapper.class),
        mock(AiChatMessageMapper.class), 3, 1_000);
    List<AiChatMessage> history = List.of(
        message("old-user", "branch-1", null, "USER", "旧资料".repeat(2_000), "DONE", 1),
        message("old-answer", "branch-1", "old-user", "ASSISTANT", "早先回答", "DONE", 2),
        message("latest-user", "branch-1", "old-answer", "USER", "最近这一问", "DONE", 3));

    Method boundedContext = AiChatService.class.getDeclaredMethod("boundedContext", List.class);
    boundedContext.setAccessible(true);
    String context = (String) boundedContext.invoke(service, history);

    assertTrue(context.length() <= 1_000);
    assertTrue(context.contains("最近这一问"), "最近问题应优先保留在预算内");
    assertTrue(context.length() < history.get(0).getContent().length(), "历史长消息不能突破预算");
  }

  @Test
  void stoppingReleasesTheActiveGenerationSoItCanBeContinuedImmediately() throws Exception {
    AiConversationMapper conversations = mock(AiConversationMapper.class);
    AiConversationBranchMapper branches = mock(AiConversationBranchMapper.class);
    AiChatMessageMapper messages = mock(AiChatMessageMapper.class);
    AiConversation conversation = new AiConversation();
    conversation.setId("conversation-1");
    conversation.setOwnerUsername("learner");
    AiConversationBranch branch = new AiConversationBranch();
    branch.setId("branch-1");
    branch.setConversationId(conversation.getId());
    AiChatMessage question = message("question-1", "branch-1", null, "USER", "原问题", "DONE", 1);
    AiChatMessage answer = message("answer-1", "branch-1", question.getId(), "ASSISTANT", "", "RUNNING", 2);
    when(conversations.selectById(conversation.getId())).thenReturn(conversation);
    when(branches.selectById(branch.getId())).thenReturn(branch);
    when(messages.selectById(answer.getId())).thenReturn(answer);
    when(messages.selectById(question.getId())).thenReturn(question);
    when(messages.selectCount(any(QueryWrapper.class))).thenReturn(0L);
    when(messages.selectList(any(QueryWrapper.class))).thenReturn(List.of());
    when(messages.update(any(), any())).thenReturn(1);
    when(messages.updateById(any(AiChatMessage.class))).thenReturn(1);

    AiChatService service = service(conversations, branches, messages);
    Class<?> streamType = java.util.Arrays.stream(AiChatService.class.getDeclaredClasses())
        .filter(type -> "ActiveStream".equals(type.getSimpleName())).findFirst().orElseThrow();
    Constructor<?> constructor = streamType.getDeclaredConstructor(AiChatMessage.class, SseEmitter.class,
        StringBuilder.class, int.class, String.class);
    constructor.setAccessible(true);
    Object activeStream = constructor.newInstance(answer, mock(SseEmitter.class), new StringBuilder(), 0, "learner");
    Field activeField = AiChatService.class.getDeclaredField("active");
    activeField.setAccessible(true);
    @SuppressWarnings("unchecked")
    Map<String, Object> active = (Map<String, Object>) activeField.get(service);
    active.put(answer.getId(), activeStream);

    service.handleStopSignal(answer.getId());

    assertEquals("STOPPED", answer.getStatus());
    org.junit.jupiter.api.Assertions.assertFalse(active.containsKey(answer.getId()));
    service.continueMessage("learner", answer.getId(), mock(SseEmitter.class));
    assertEquals("FAILED", answer.getStatus(), "Continuation should start; the blank test key then ends it clearly");
  }

  @Test
  void stopPersistsSharedStateAndPublishesSignalForTheReplicaHoldingTheStream() {
    AiConversationMapper conversations = mock(AiConversationMapper.class);
    AiConversationBranchMapper branches = mock(AiConversationBranchMapper.class);
    AiChatMessageMapper messages = mock(AiChatMessageMapper.class);
    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    AiConversation conversation = new AiConversation();
    conversation.setId("conversation-1");
    conversation.setOwnerUsername("learner");
    AiChatMessage answer = message("answer-remote", "branch-1", "question-1", "ASSISTANT", "partial", "RUNNING", 2);
    when(messages.selectById(answer.getId())).thenReturn(answer);
    when(conversations.selectById(conversation.getId())).thenReturn(conversation);
    when(messages.update(any(), any())).thenReturn(1);

    AiChatService service = new AiChatService(conversations, branches, messages, WebClient.builder(),
        new ObjectMapper(), mock(RagContextService.class), "https://api.dify.ai/v1", "", 12, 16_000, redis);

    assertTrue(service.stop("learner", answer.getId()));

    verify(redis).convertAndSend(AiGenerationControlConfig.STOP_CHANNEL, answer.getId());
  }

  private AiChatService service(AiConversationMapper conversations, AiConversationBranchMapper branches,
      AiChatMessageMapper messages) {
    return service(conversations, branches, messages, 12, 16_000);
  }

  private AiChatService service(AiConversationMapper conversations, AiConversationBranchMapper branches,
      AiChatMessageMapper messages, int contextMaxMessages, int contextMaxChars) {
    return new AiChatService(conversations, branches, messages, WebClient.builder(), new ObjectMapper(),
        mock(RagContextService.class), "https://api.dify.ai/v1", "", contextMaxMessages, contextMaxChars,
        mock(StringRedisTemplate.class));
  }

  private AiChatMessage message(String id, String branchId, String parentId, String role, String content,
      String status, int minute) {
    AiChatMessage message = new AiChatMessage();
    message.setId(id);
    message.setConversationId("conversation-1");
    message.setBranchId(branchId);
    message.setParentMessageId(parentId);
    message.setRole(role);
    message.setContent(content);
    message.setStatus(status);
    message.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, minute));
    return message;
  }
}
