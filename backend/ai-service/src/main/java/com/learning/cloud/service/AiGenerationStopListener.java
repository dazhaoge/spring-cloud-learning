package com.learning.cloud.service;

import java.nio.charset.StandardCharsets;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

/** Receives cross-instance cancellation signals; the database state remains the durable source. */
@Component
public class AiGenerationStopListener implements MessageListener {
  private final AiChatService aiChatService;

  public AiGenerationStopListener(AiChatService aiChatService) {
    this.aiChatService = aiChatService;
  }

  @Override
  public void onMessage(Message message, byte[] pattern) {
    String messageId = new String(message.getBody(), StandardCharsets.UTF_8);
    if (!messageId.isBlank()) aiChatService.handleStopSignal(messageId);
  }
}
