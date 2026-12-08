package com.learning.cloud.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** 使用 Elasticsearch REST API 实现 mapping、批量索引与多字段全文检索。 */
@Service
@ConditionalOnProperty(name = "app.elasticsearch.enabled", havingValue = "true")
public class ElasticsearchDemoService {
  private static final String INDEX = "learning-forms";
  private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};
  private final RestClient client;
  private final JdbcTemplate jdbc;
  private final ObjectMapper json;

  public ElasticsearchDemoService(RestClient.Builder builder, JdbcTemplate jdbc, ObjectMapper json,
      @Value("${app.elasticsearch.url:http://localhost:9200}") String baseUrl) {
    this.client = builder.baseUrl(baseUrl).build(); this.jdbc = jdbc; this.json = json;
  }

  public Map<String, Object> search(String keyword, int page, int size) {
    if (page < 1 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分页参数范围：page >= 1，size 为 1 到 100");
    if ((long) (page - 1) * size + size > 10_000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "深分页请改用 search_after 游标分页");
    String term = keyword == null ? "" : keyword.trim();
    Map<String, Object> query;
    if (term.isBlank()) query = Map.of("match_all", Map.of());
    else query = Map.of("multi_match", Map.of("query", term,
        "fields", List.of("name^3", "description"), "type", "best_fields"));
    Map<String, Object> request = Map.of(
        "from", (page - 1) * size,
        "size", size,
        "track_total_hits", false,
        "query", query,
        "sort", List.of(Map.of("_score", "desc"), Map.of("createdAt", "desc"), Map.of("id", "asc")));
    return client.post().uri("/{index}/_search", INDEX).contentType(MediaType.APPLICATION_JSON)
        .body(request).retrieve().body(JSON_MAP);
  }

  public Map<String, Object> reindex() {
    List<Map<String, Object>> rows = jdbc.queryForList(
        "SELECT id, name, description, created_at AS createdAt FROM demo_form WHERE deleted = 0 ORDER BY id");
    String targetIndex = INDEX + "-" + UUID.randomUUID().toString().replace("-", "");
    createIndex(targetIndex);
    StringBuilder bulk = new StringBuilder();
    try {
      for (Map<String, Object> row : rows) {
        long id = ((Number) row.get("id")).longValue();
        bulk.append(json.writeValueAsString(Map.of("index", Map.of("_index", targetIndex, "_id", id)))).append('\n');
        Map<String, Object> doc = new LinkedHashMap<>(row);
        Object createdAt = doc.get("createdAt");
        if (createdAt instanceof Timestamp timestamp) doc.put("createdAt", timestamp.toLocalDateTime().toString());
        else if (createdAt instanceof LocalDateTime dateTime) doc.put("createdAt", dateTime.toString());
        else if (createdAt != null) doc.put("createdAt", createdAt.toString());
        bulk.append(json.writeValueAsString(doc)).append('\n');
      }
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("生成 ES bulk 文档失败", ex);
    }
    Map<String, Object> response = Map.of();
    if (!bulk.isEmpty()) {
      response = client.post().uri("/_bulk").contentType(MediaType.parseMediaType("application/x-ndjson"))
          .body(bulk.toString()).retrieve().body(JSON_MAP);
      if (response == null || Boolean.TRUE.equals(response.get("errors"))) {
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Bulk 索引有失败项，未切换搜索别名");
      }
    }
    switchSearchAlias(targetIndex);
    return Map.of("indexed", rows.size(), "targetIndex", targetIndex, "errors", false, "result", response);
  }

  private void createIndex(String index) {
    Map<String, Object> mapping = Map.of("mappings", Map.of("properties", Map.of(
        "id", Map.of("type", "long"),
        "name", Map.of("type", "text", "fields", Map.of("keyword", Map.of("type", "keyword"))),
        "description", Map.of("type", "text"),
        "createdAt", Map.of("type", "date", "format", "strict_date_optional_time||epoch_millis"))));
    client.put().uri("/{index}", index).contentType(MediaType.APPLICATION_JSON).body(mapping).retrieve().toBodilessEntity();
  }

  private void switchSearchAlias(String newIndex) {
    List<Map<String, Object>> actions = new ArrayList<>();
    try {
      Map<String, Object> current = client.get().uri("/_alias/{alias}", INDEX).retrieve().body(JSON_MAP);
      if (current != null) {
        for (String index : current.keySet()) {
          actions.add(Map.of("remove", Map.of("index", index, "alias", INDEX)));
        }
      }
    } catch (HttpClientErrorException.NotFound noAliasYet) {
      // First index build: only add the alias below.
    }
    actions.add(Map.of("add", Map.of("index", newIndex, "alias", INDEX)));
    client.post().uri("/_aliases").contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("actions", actions)).retrieve().toBodilessEntity();
  }
}
