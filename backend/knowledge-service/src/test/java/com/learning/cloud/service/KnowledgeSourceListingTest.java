package com.learning.cloud.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.entity.KnowledgeSource;
import com.learning.cloud.mapper.KnowledgeIngestionJobMapper;
import com.learning.cloud.mapper.KnowledgeSourceMapper;
import com.learning.cloud.vo.KnowledgeSourceVo;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.reactive.function.client.WebClient;

class KnowledgeSourceListingTest {
  @Test
  void returnsAllowlistedDatasetSourcesUsingSharedPaginationContract() {
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    KnowledgeSource source = new KnowledgeSource();
    source.setId("source-1");
    source.setDatasetId("dataset-1");
    source.setSourceType("WEIBO");
    source.setTitle("江南发行信息");
    source.setCanonicalUrl("https://example.test/post");
    source.setPublishedAt(LocalDateTime.of(2026, 12, 1, 8, 0));
    source.setImportedAt(LocalDateTime.of(2026, 12, 2, 3, 0));
    source.setExpiresAt(LocalDateTime.of(2027, 3, 1, 8, 0));
    source.setStatus("SUCCEEDED");
    when(sources.selectCount(any(QueryWrapper.class))).thenReturn(12L);
    when(sources.selectList(any(QueryWrapper.class))).thenReturn(List.of(source));

    KnowledgeIngestionService service = new KnowledgeIngestionService(
        mock(KnowledgeIngestionJobMapper.class), sources, dify, mock(ImageOcrClient.class),
        mock(DifyImageCaptionClient.class), mock(RabbitTemplate.class), WebClient.builder(),
        new ObjectMapper(), "target/knowledge-test-uploads", 50_000_000, 10_000_000);

    PageResult<KnowledgeSourceVo> result = service.listSources("dataset-1", 2, 5);

    verify(dify).requireManagedDataset("dataset-1");
    assertThat(result.items()).singleElement().satisfies(item -> {
      assertThat(item.title()).isEqualTo("江南发行信息");
      assertThat(item.url()).isEqualTo("https://example.test/post");
      assertThat(item.status()).isEqualTo("SUCCEEDED");
    });
    assertThat(result.total()).isEqualTo(12);
    assertThat(result.page()).isEqualTo(2);
    assertThat(result.size()).isEqualTo(5);
    assertThat(result.totalPages()).isEqualTo(3);

    ArgumentCaptor<QueryWrapper<KnowledgeSource>> queryCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
    verify(sources).selectList(queryCaptor.capture());
    assertThat(queryCaptor.getValue().getSqlSegment()).contains("dataset_id", "imported_at", "LIMIT 5 OFFSET 5");
    assertThat(queryCaptor.getValue().getSqlSelect()).doesNotContain("content_hash");
  }
}
