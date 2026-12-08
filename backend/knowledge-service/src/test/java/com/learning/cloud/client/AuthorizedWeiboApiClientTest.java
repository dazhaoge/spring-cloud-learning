package com.learning.cloud.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class AuthorizedWeiboApiClientTest {
  @Test
  void parsesOfficialCliResultEnvelopeAndStringCursor() throws Exception {
    AuthorizedWeiboApiClient client = new AuthorizedWeiboApiClient(WebClient.builder());
    var response = new ObjectMapper().readTree("""
        {"result":{"statuses":[{"idstr":"official-1","text_raw":"授权内容",
          "created_at":"2026-12-01T01:00:00+08:00","url":"https://weibo.com/official-1"}],
          "next_cursor":"cursor-next"}}
        """);

    var page = client.parseCliResponse(response, 1, 100);

    assertThat(page.posts()).hasSize(1);
    assertThat(page.posts().get(0).id()).isEqualTo("official-1");
    assertThat(page.posts().get(0).publishedAt()).isEqualTo(LocalDateTime.of(2026, 11, 30, 17, 0));
    assertThat(page.hasMore()).isTrue();
    assertThat(page.nextCursor()).isEqualTo("cursor-next");
  }

  @Test
  void prefersCanonicalImagesArrayAndDeduplicatesIt() {
    String body = """
        {"data":[{"idstr":"post-1","text_raw":"图片微博",
          "created_at":"2026-12-01T01:00:00Z",
          "images":[{"url":"https://cdn.example/a.jpg"},{"original":{"url":"https://cdn.example/b.png"}}],
          "pic_urls":[{"thumbnail_pic":"https://cdn.example/a.jpg"}],
          "pic_infos":{"image-3":{"large":{"url":"https://cdn.example/c.webp"}}}}],
         "has_more":false}
        """;
    ExchangeFunction exchange = request -> Mono.just(ClientResponse.create(HttpStatus.OK)
        .header("Content-Type", "application/json").body(body).build());
    AuthorizedWeiboApiClient client = new AuthorizedWeiboApiClient(WebClient.builder().exchangeFunction(exchange));

    var post = client.fetch("https://weibo.example/posts", "test-token",
        LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2027, 1, 1, 0, 0), 1).posts().get(0);

    assertThat(post.imageUrls()).containsExactly("https://cdn.example/a.jpg", "https://cdn.example/b.png");
  }

  @Test
  void readsLargestAvailableImageFromPicInfosWhenCanonicalImagesAreMissing() {
    String body = """
        {"statuses":[{"id":"post-2","text":"带图片",
          "created_at":"2026-12-01T01:00:00Z",
          "pic_urls":[{"thumbnail_pic":"https://cdn.example/thumb.jpg"}],
          "pic_infos":{"image-1":{"large":{"url":"https://cdn.example/large.jpg"}}}}],
         "has_more":false}
        """;
    ExchangeFunction exchange = request -> Mono.just(ClientResponse.create(HttpStatus.OK)
        .header("Content-Type", "application/json").body(body).build());
    AuthorizedWeiboApiClient client = new AuthorizedWeiboApiClient(WebClient.builder().exchangeFunction(exchange));

    var post = client.fetch("https://weibo.example/posts", "test-token",
        LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2027, 1, 1, 0, 0), 1).posts().get(0);

    assertThat(post.imageUrls()).containsExactly("https://cdn.example/large.jpg");
  }
}
