package com.learning.cloud.client;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

/** Converts authorized provider responses into the stable contract used by sync jobs. */
@Component
public class AuthorizedWeiboApiClient {
  private static final DateTimeFormatter WEIBO_DATE = new DateTimeFormatterBuilder().parseCaseInsensitive()
      .appendPattern("EEE MMM d HH:mm:ss xx uuuu").toFormatter(Locale.US);
  private final WebClient webClient;
  private final OfficialWeiboCli officialCli;

  @Autowired
  public AuthorizedWeiboApiClient(WebClient.Builder builder, OfficialWeiboCli officialCli) {
    this.webClient = builder.build();
    this.officialCli = officialCli;
  }

  /** Compatibility constructor used by REST adapter unit tests. */
  public AuthorizedWeiboApiClient(WebClient.Builder builder) {
    this(builder, null);
  }

  public WeiboPage fetch(String apiUrl, String accessToken, LocalDateTime since, LocalDateTime until, int page) {
    String separator = apiUrl.contains("?") ? "&" : "?";
    String uri = apiUrl + separator + "since={since}&until={until}&page={page}";
    JsonNode response = webClient.get().uri(uri, since, until, page)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
        .accept(MediaType.APPLICATION_JSON).retrieve().bodyToMono(JsonNode.class).block(Duration.ofSeconds(30));
    if (response == null) throw new IllegalStateException("微博接口返回空响应");

    return parseCliResponse(response, page, 100);
  }

  public WeiboPage fetchOfficialCli(LocalDateTime since, LocalDateTime until, int page) {
    return fetchOfficialCli(since, until, page, null);
  }

  public WeiboPage fetchOfficialCli(LocalDateTime since, LocalDateTime until, int page, String cursor) {
    if (officialCli == null) throw new IllegalStateException("官方微博 CLI 未配置");
    return officialCli.fetch(since, until, page, cursor, this);
  }

  public boolean isOfficialCliConfigured() {
    return officialCli != null && officialCli.isReady();
  }

  public WeiboPage parseCliResponse(JsonNode response, int page, int count) {
    JsonNode payload = response.path("result").isMissingNode() ? response.path("data") : response.path("result");
    if (payload.isMissingNode() || payload.isNull()) payload = response;
    JsonNode postsNode = payload.isArray() ? payload : payload.path("data");
    if (!postsNode.isArray()) postsNode = payload.path("statuses");
    if (!postsNode.isArray()) postsNode = payload.path("posts");
    if (!postsNode.isArray()) postsNode = payload.path("items");
    if (!postsNode.isArray()) throw new IllegalStateException("微博接口响应缺少 data/statuses 数组");
    List<WeiboPost> posts = new ArrayList<>();
    for (JsonNode post : postsNode) {
      String id = firstText(post, "idstr", "id");
      String text = firstText(post, "text_raw", "text");
      if (id.isBlank() || text.isBlank()) continue;
      LocalDateTime publishedAt = parsePostDate(firstText(post, "created_at"));
      if (publishedAt == null) {
        throw new IllegalStateException("微博接口帖子缺少有效 created_at，已拒绝导入以保证同步时间窗和 90 天保留规则");
      }
      posts.add(new WeiboPost(id, text, publishedAt,
          firstText(post, "url", "permalink", "scheme"), imageUrls(post)));
    }
    JsonNode pagination = hasPaginationMetadata(payload) ? payload : response;
    boolean more = hasPaginationMetadata(pagination) ? hasMore(pagination) : posts.size() >= count;
    String nextCursor = pagination.path("next_cursor").isMissingNode() || pagination.path("next_cursor").isNull()
        ? "" : pagination.path("next_cursor").asText("").trim();
    if ("0".equals(nextCursor)) nextCursor = "";
    return new WeiboPage(List.copyOf(posts), more, nextCursor);
  }

  private boolean hasPaginationMetadata(JsonNode response) {
    return response.has("has_more") || response.has("next_cursor") || response.has("next_page");
  }

  private boolean hasMore(JsonNode response) {
    JsonNode more = response.path("has_more");
    if (more.isBoolean()) return more.asBoolean();
    if (more.isNumber()) return more.asInt() != 0;
    if (more.isTextual()) return "true".equalsIgnoreCase(more.asText()) || "1".equals(more.asText());
    if (response.has("next_page")) return !response.path("next_page").isNull()
        && !response.path("next_page").asText("").isBlank();
    String nextCursor = response.path("next_cursor").asText("").trim();
    return !nextCursor.isBlank() && !"0".equals(nextCursor);
  }

  private List<String> imageUrls(JsonNode post) {
    Set<String> urls = new LinkedHashSet<>();
    JsonNode images = post.path("images");
    if (images.isArray() && !images.isEmpty()) {
      addImageUrls(images, urls);
      return urls.stream().limit(9).toList();
    }
    JsonNode picInfos = post.path("pic_infos");
    if (picInfos.isObject()) {
      picInfos.fields().forEachRemaining(entry -> addImageUrl(entry.getValue(), urls));
    }
    if (urls.isEmpty()) addImageUrls(post.path("pic_urls"), urls);
    return urls.stream().limit(9).toList();
  }

  private void addImageUrls(JsonNode images, Set<String> urls) {
    if (images.isArray()) images.forEach(image -> addImageUrl(image, urls));
  }

  private void addImageUrl(JsonNode image, Set<String> urls) {
    if (image.isTextual()) {
      String value = image.asText().trim();
      if (!value.isBlank()) urls.add(value);
      return;
    }
    for (String key : List.of("original", "largest", "large", "url", "thumbnail_pic", "thumbnail")) {
      JsonNode candidate = image.path(key);
      String value = candidate.isTextual() ? candidate.asText().trim() : candidate.path("url").asText("").trim();
      if (!value.isBlank()) {
        urls.add(value);
        return;
      }
    }
  }

  private String firstText(JsonNode node, String... names) {
    for (String name : names) {
      JsonNode value = node.path(name);
      if (!value.isMissingNode() && !value.isNull()) {
        String text = value.asText("").trim();
        if (!text.isBlank()) return text;
      }
    }
    return "";
  }

  private LocalDateTime parsePostDate(String value) {
    if (value.isBlank()) return null;
    try { return OffsetDateTime.parse(value).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime(); }
    catch (Exception ignored) {
      try {
        return OffsetDateTime.parse(value, WEIBO_DATE).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
      } catch (Exception notOffsetDateTime) {
        try { return LocalDateTime.parse(value); }
        catch (Exception invalid) { return null; }
      }
    }
  }

  public record WeiboPage(List<WeiboPost> posts, boolean hasMore, String nextCursor) {
    public WeiboPage(List<WeiboPost> posts, boolean hasMore) { this(posts, hasMore, ""); }
  }
  public record WeiboPost(String id, String text, LocalDateTime publishedAt, String url, List<String> imageUrls) {}
}
