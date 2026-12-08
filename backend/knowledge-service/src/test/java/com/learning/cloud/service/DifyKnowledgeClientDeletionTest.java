package com.learning.cloud.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

class DifyKnowledgeClientDeletionTest {
  @Test
  void treatsMissingDocumentAsAlreadyDeleted() {
    DifyKnowledgeClient client = client(HttpStatus.NOT_FOUND);

    assertThat(client.deleteDocument("dataset-allowed", "already-deleted")).isNull();
  }

  @Test
  void keepsServerErrorsRetryable() {
    DifyKnowledgeClient client = client(HttpStatus.BAD_GATEWAY);

    assertThatThrownBy(() -> client.deleteDocument("dataset-allowed", "document-1"))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
            .isEqualTo(HttpStatus.BAD_GATEWAY));
  }

  private DifyKnowledgeClient client(HttpStatus responseStatus) {
    WebClient.Builder builder = WebClient.builder().exchangeFunction(request ->
        Mono.just(ClientResponse.create(responseStatus).build()));
    return new DifyKnowledgeClient(builder, new ObjectMapper(), "https://dify.example/v1", "secret",
        "dataset-allowed", "JJLIN");
  }
}
