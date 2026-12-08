package com.learning.cloud.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.vo.KnowledgeDatasetVo;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

class DifyKnowledgeClientAuthorizationTest {
  @Test
  void allowsOnlyDatasetsConfiguredByTheOperator() {
    DifyKnowledgeClient client = client("dataset-allowed,dataset-second", "secret");

    client.requireManagedDataset("dataset-allowed");
    assertThat(client.managesDataset("dataset-allowed")).isTrue();
    assertThat(client.managesDataset("dataset-other")).isFalse();

    assertThatThrownBy(() -> client.requireManagedDataset("dataset-other"))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN));
  }

  @Test
  void reportsMissingServerKeyAsUnavailableInsteadOfAllowingAWrite() {
    DifyKnowledgeClient client = client("dataset-allowed", "");

    assertThat(client.managesDataset("dataset-allowed")).isFalse();
    assertThatThrownBy(() -> client.requireManagedDataset("dataset-allowed"))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
            .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
  }

  @Test
  void listsOnlyConfiguredDatasetsWithoutCallingWorkspaceEnumerationApi() {
    WebClient.Builder builder = WebClient.builder().exchangeFunction(request ->
        Mono.error(new AssertionError("Dataset-scoped keys must not enumerate the Dify workspace")));
    DifyKnowledgeClient client = new DifyKnowledgeClient(builder, new ObjectMapper(), "https://dify.example/v1",
        "secret", "dataset-allowed,dataset-second", "JJLIN,Other dataset");

    List<KnowledgeDatasetVo> datasets = client.datasets(1, 20);

    assertThat(datasets).extracting(KnowledgeDatasetVo::id)
        .containsExactly("dataset-allowed", "dataset-second");
    assertThat(datasets).extracting(KnowledgeDatasetVo::name)
        .containsExactly("JJLIN", "Other dataset");
  }

  private DifyKnowledgeClient client(String datasetIds, String key) {
    return new DifyKnowledgeClient(WebClient.builder(), new ObjectMapper(), "https://dify.example/v1", key,
        datasetIds, "JJLIN");
  }
}
