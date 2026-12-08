package com.learning.cloud.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.learning.cloud.vo.KnowledgeDatasetVo;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.reactive.function.client.WebClient;

/** 服务端调用 Dify Knowledge API；密钥只从环境变量读取，绝不返回给浏览器。 */
@Service
public class DifyKnowledgeClient {
  private final WebClient client;
  private final String baseUrl;
  private final String apiKey;
  private final ObjectMapper json;
  private final List<String> datasetIds;
  private final List<String> datasetNames;

  public DifyKnowledgeClient(WebClient.Builder builder, ObjectMapper json,
      @Value("${app.dify.base-url:http://localhost/v1}") String baseUrl,
      @Value("${app.dify.knowledge-api-key:}") String apiKey,
      @Value("${app.dify.dataset-ids:}") String datasetIds,
      @Value("${app.dify.dataset-names:}") String datasetNames) {
    this.client = builder.build();
    this.baseUrl = baseUrl.replaceAll("/$", "");
    this.apiKey = apiKey;
    this.json = json;
    this.datasetIds = csv(datasetIds);
    this.datasetNames = csv(datasetNames);
  }

  public Map<String, Object> status() {
    return Map.of("configured", !apiKey.isBlank() && !datasetIds.isEmpty(),
        "apiKeyConfigured", !apiKey.isBlank(), "datasetCount", datasetIds.size(),
        "baseUrl", baseUrl, "provider", "Dify Knowledge API", "secretStoredOnServer", true);
  }

  /**
   * A dataset-scoped API key cannot list every workspace dataset. Return only the IDs
   * explicitly configured by the operator, preserving least-privilege access.
   */
  public List<KnowledgeDatasetVo> datasets(int page, int limit) {
    requireKey();
    int safePage = Math.max(1, page);
    int safeLimit = Math.max(1, Math.min(100, limit));
    long offset = (long) (safePage - 1) * safeLimit;
    if (offset >= datasetIds.size()) return List.of();
    int start = (int) offset;
    int end = Math.min(start + safeLimit, datasetIds.size());
    return java.util.stream.IntStream.range(start, end)
        .mapToObj(index -> new KnowledgeDatasetVo(datasetIds.get(index), datasetName(index)))
        .toList();
  }

  /** Reject dataset IDs supplied by clients unless an operator explicitly allowlisted them. */
  public void requireManagedDataset(String datasetId) {
    if (apiKey.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
        "尚未配置 DIFY_KNOWLEDGE_API_KEY");
    if (!datasetIds.contains(datasetId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,
        "该知识库不在服务端 DIFY_DATASET_IDS 允许列表中");
  }

  /** Check the operator allowlist without making an upstream call or revealing credentials. */
  public boolean managesDataset(String datasetId) {
    return !apiKey.isBlank() && datasetId != null && datasetIds.contains(datasetId);
  }

  private String datasetName(int index) {
    if (index < datasetNames.size() && !datasetNames.get(index).isBlank()) return datasetNames.get(index);
    String id = datasetIds.get(index);
    return "知识库 " + (index + 1) + " (" + id.substring(0, Math.min(8, id.length())) + ")";
  }

  private List<String> csv(String values) {
    return values == null || values.isBlank() ? List.of()
        : Arrays.stream(values.split(",")).map(String::trim).filter(value -> !value.isBlank()).limit(20).toList();
  }

  /** Dify handles parser/indexing for uploaded PDF, Office, CSV and image formats configured in the dataset. */
  public JsonNode createByFile(String datasetId, Path path, String displayName) {
    requireManagedDataset(datasetId);
    MultipartBodyBuilder form = new MultipartBodyBuilder();
    form.part("file", new FileSystemResource(path)).filename(displayName);
    form.part("data", json.valueToTree(Map.of("indexing_technique", "high_quality",
        "process_rule", Map.of("mode", "automatic"))).toString()).contentType(MediaType.APPLICATION_JSON);
    try {
      return client.post().uri(baseUrl + "/datasets/" + datasetId + "/document/create-by-file")
          .contentType(MediaType.MULTIPART_FORM_DATA).header("Authorization", "Bearer " + apiKey)
          .body(org.springframework.web.reactive.function.BodyInserters.fromMultipartData(form.build()))
          .retrieve().bodyToMono(JsonNode.class).block();
    } catch (Exception error) {
      throw upstreamFailure("Dify 文件导入失败", error);
    }
  }

  /** Website and authorized social posts are normalized to text before Dify's async indexing pipeline. */
  public JsonNode createByText(String datasetId, String name, String text) {
    requireManagedDataset(datasetId);
    Map<String, Object> payload = Map.of("name", name, "text", text, "indexing_technique", "high_quality",
        "process_rule", Map.of("mode", "automatic"));
    try {
      return client.post().uri(baseUrl + "/datasets/" + datasetId + "/document/create-by-text")
          .contentType(MediaType.APPLICATION_JSON).header("Authorization", "Bearer " + apiKey)
          .bodyValue(payload).retrieve().bodyToMono(JsonNode.class).block();
    } catch (Exception error) {
      throw upstreamFailure("Dify 文本导入失败", error);
    }
  }

  public JsonNode deleteDocument(String datasetId, String documentId) {
    requireManagedDataset(datasetId);
    try {
      return client.delete().uri(baseUrl + "/datasets/" + datasetId + "/documents/" + documentId)
          .header("Authorization", "Bearer " + apiKey).retrieve()
          // Expiration cleanup is retried after partial failures. If Dify deleted the document
          // before MySQL failed, a later DELETE returns 404 and must still be considered complete.
          .onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(), response ->
              reactor.core.publisher.Mono.empty())
          .bodyToMono(JsonNode.class).block();
    } catch (Exception error) {
      throw upstreamFailure("Dify 文档清理失败", error);
    }
  }

  public JsonNode indexingStatus(String datasetId, String batchId) {
    requireManagedDataset(datasetId);
    try {
      return client.get().uri(baseUrl + "/datasets/" + datasetId + "/documents/" + batchId + "/indexing-status")
          .header("Authorization", "Bearer " + apiKey).retrieve().bodyToMono(JsonNode.class).block();
    } catch (Exception error) {
      throw upstreamFailure("查询 Dify 索引状态失败", error);
    }
  }

  /** True while at least one document in the batch is waiting or still being indexed. */
  public boolean isIndexing(String datasetId, String batchId) {
    JsonNode response = indexingStatus(datasetId, batchId);
    return response.path("data").findValuesAsText("indexing_status").stream()
        .anyMatch(status -> !"completed".equalsIgnoreCase(status) && !"error".equalsIgnoreCase(status));
  }

  private ResponseStatusException upstreamFailure(String message, Exception error) {
    return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
  }

  private void requireKey() {
    if (apiKey.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
        "尚未配置 DIFY_KNOWLEDGE_API_KEY，请在 knowledge-service 环境变量中设置 Dify 知识库密钥");
  }
}
