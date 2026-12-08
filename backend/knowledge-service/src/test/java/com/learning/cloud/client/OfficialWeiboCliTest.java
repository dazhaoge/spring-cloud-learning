package com.learning.cloud.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

class OfficialWeiboCliTest {
  private final ObjectMapper json = new ObjectMapper();

  @Test
  void buildsOnlyArgumentsAdvertisedByTheAuthorizedCommandSchema() throws Exception {
    AtomicReference<List<String>> invocation = new AtomicReference<>();
    OfficialWeiboCli cli = cli(args -> {
      if (args.get(0).equals("commands")) {
        return tree("""
            {"command":{"flags":[
              {"name":"count","required":false},
              {"name":"page","required":false},
              {"name":"uid","required":true},
              {"name":"start_time","required":false},
              {"name":"end_time","required":false}]}}
            """);
      }
      invocation.set(args);
      return tree("""
          {"result":{"statuses":[{"id":"p-1","text":"text",
            "created_at":"2026-12-01T00:00:00Z"}],"has_more":false}}
          """);
    }, "1699432410");

    var page = cli.fetch(LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0),
        3, new AuthorizedWeiboApiClient(WebClient.builder()));

    assertThat(invocation.get()).containsExactly("statuses", "user_timeline/other", "--output", "json",
        "--count", "20", "--page", "3", "--start_time",
        String.valueOf(LocalDateTime.of(2026, 11, 1, 0, 0).toEpochSecond(java.time.ZoneOffset.UTC)),
        "--end_time", String.valueOf(LocalDateTime.of(2026, 12, 1, 0, 0).toEpochSecond(java.time.ZoneOffset.UTC)),
        "--uid", "1699432410");
    assertThat(page.posts()).extracting(AuthorizedWeiboApiClient.WeiboPost::id).containsExactly("p-1");
    assertThat(page.hasMore()).isFalse();
  }

  @Test
  void refusesToSyncWhenTheOfficialCommandDoesNotExposePageBasedResumption() throws Exception {
    AtomicReference<Integer> calls = new AtomicReference<>(0);
    OfficialWeiboCli cli = cli(args -> {
      calls.set(calls.get() + 1);
      return tree("""
          {"command":{"flags":[{"name":"count","required":false}]}}
          """);
    }, "");

    assertThatThrownBy(() -> cli.fetch(LocalDateTime.now().minusDays(30), LocalDateTime.now(), 1,
        new AuthorizedWeiboApiClient(WebClient.builder())))
        .isInstanceOf(IllegalStateException.class).hasMessageContaining("没有暴露页码或游标参数");
    assertThat(calls.get()).isEqualTo(1);
  }

  @Test
  void resumesWithCursorWhenTheOfficialCommandUsesCursorPagination() throws Exception {
    List<List<String>> invocations = new java.util.ArrayList<>();
    OfficialWeiboCli cli = cli(args -> {
      if (args.get(0).equals("commands")) {
        return tree("""
            {"command":{"flags":[{"name":"count","required":false},
              {"name":"cursor","required":false}]}}
            """);
      }
      invocations.add(args);
      return tree("""
          {"result":{"statuses":[],"has_more":false}}
          """);
    }, "");

    cli.fetch(LocalDateTime.now().minusDays(30), LocalDateTime.now(), 1, "cursor-next",
        new AuthorizedWeiboApiClient(WebClient.builder()));

    assertThat(invocations.get(0)).containsExactly("statuses", "user_timeline/other", "--output", "json",
        "--count", "20", "--cursor", "cursor-next");
    assertThat(invocations.get(0)).doesNotContain("--page");
  }

  @Test
  void refusesCursorPageWithoutNextCursorInsteadOfRepeatingTheSamePage() throws Exception {
    OfficialWeiboCli cli = cli(args -> {
      if (args.get(0).equals("commands")) {
        return tree("""
            {"command":{"flags":[{"name":"cursor","required":false}]}}
            """);
      }
      return tree("""
          {"result":{"statuses":[],"has_more":true}}
          """);
    }, "");

    assertThatThrownBy(() -> cli.fetch(LocalDateTime.now().minusDays(30), LocalDateTime.now(), 1,
        null, new AuthorizedWeiboApiClient(WebClient.builder())))
        .isInstanceOf(IllegalStateException.class).hasMessageContaining("没有返回 next_cursor");
  }

  @Test
  void failsWhenARequiredAccountIdWasNotConfigured() throws Exception {
    OfficialWeiboCli cli = cli(args -> {
      if (args.get(0).equals("commands")) {
        return tree("""
            {"command":{"flags":[{"name":"page","required":false},
              {"name":"uid","required":true}]}}
            """);
      }
      return tree("{}");
    }, "");

    assertThatThrownBy(() -> cli.fetch(LocalDateTime.now().minusDays(30), LocalDateTime.now(), 1,
        new AuthorizedWeiboApiClient(WebClient.builder())))
        .isInstanceOf(IllegalStateException.class).hasMessageContaining("WEIBO_TARGET_USER_ID");
  }

  private OfficialWeiboCli cli(java.util.function.Function<List<String>, JsonNode> executor, String targetUserId) {
    return new OfficialWeiboCli(json, "node", "", "test-access-token", "", targetUserId,
        "statuses", "user_timeline/other", 20, executor);
  }

  private JsonNode tree(String source) {
    try { return json.readTree(source); }
    catch (Exception error) { throw new IllegalArgumentException(error); }
  }
}
