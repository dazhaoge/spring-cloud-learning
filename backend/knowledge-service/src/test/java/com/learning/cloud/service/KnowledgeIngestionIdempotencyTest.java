package com.learning.cloud.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.learning.cloud.dto.WeiboImportDto;
import com.learning.cloud.entity.KnowledgeIngestionJob;
import com.learning.cloud.entity.KnowledgeSource;
import com.learning.cloud.mapper.KnowledgeIngestionJobMapper;
import com.learning.cloud.mapper.KnowledgeSourceMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.reactive.function.client.WebClient;

class KnowledgeIngestionIdempotencyTest {
  private static final String DATASET_ID = "00000000-0000-0000-0000-000000000001";

  @Test
  void letsUniqueDatabaseInsertDecideConcurrentDuplicateInsteadOfFailingRequest() {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    KnowledgeSource concurrentWinner = new KnowledgeSource();
    concurrentWinner.setId("winner-source");
    concurrentWinner.setStatus("QUEUED");
    when(sources.selectOne(any(QueryWrapper.class))).thenReturn(null, concurrentWinner);
    when(sources.insertIgnore(any(KnowledgeSource.class))).thenReturn(0);

    var result = service(jobs, sources).submitWeibo("admin",
        new WeiboImportDto(DATASET_ID, "post-123", "同一条授权微博正文", null, "2026-12-01T08:30:00"));

    assertThat(result).containsEntry("status", "DUPLICATE").containsEntry("sourceId", "winner-source");
    verify(jobs, never()).insert(any(KnowledgeIngestionJob.class));
  }

  @Test
  void createsOneJobWhenAtomicSourceInsertWins() {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    when(sources.selectOne(any(QueryWrapper.class))).thenReturn(null);
    when(sources.insertIgnore(any(KnowledgeSource.class))).thenReturn(1);

    var result = service(jobs, sources).submitWeibo("admin",
        new WeiboImportDto(DATASET_ID, "post-456", "新的授权微博正文", null, "2026-12-01T08:30:00"));

    assertThat(result).containsEntry("status", "QUEUED");
    ArgumentCaptor<KnowledgeSource> captured = ArgumentCaptor.forClass(KnowledgeSource.class);
    verify(sources).insertIgnore(captured.capture());
    assertThat(captured.getValue().getPublishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 30));
    assertThat(captured.getValue().getExpiresAt()).isEqualTo(LocalDateTime.of(2027, 3, 1, 8, 30));
    verify(jobs).insert(any(KnowledgeIngestionJob.class));
  }

  @Test
  void doesNotQueueSecondRetryWhenAnotherRequestAlreadyClaimedFailedSource() {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    KnowledgeSource failed = new KnowledgeSource();
    failed.setId("failed-source");
    failed.setStatus("FAILED");
    when(sources.selectOne(any(QueryWrapper.class))).thenReturn(failed);
    when(sources.update(any(KnowledgeSource.class), any(UpdateWrapper.class))).thenReturn(0);

    var result = service(jobs, sources).submitWeibo("admin",
        new WeiboImportDto(DATASET_ID, "failed-post", "重新尝试导入", null, "2026-12-01T08:30:00"));

    assertThat(result).containsEntry("status", "DUPLICATE").containsEntry("sourceId", "failed-source");
    verify(jobs, never()).insert(any(KnowledgeIngestionJob.class));
  }

  @Test
  void rejectsExternalIdsLongerThanTheIndexedPrefix() {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service(jobs, sources).submitWeibo("admin",
        new WeiboImportDto(DATASET_ID, "x".repeat(192), "微博正文", null, null)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("191 个字符");
    verify(sources, never()).insertIgnore(any(KnowledgeSource.class));
  }

  @Test
  void rejectsWeiboWithoutPublishedAtInsteadOfStartingRetentionAtImportTime() {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service(jobs, sources).submitWeibo("admin",
        new WeiboImportDto(DATASET_ID, "post-no-date", "缺少发布时间", null, null)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("必须提供有效的 publishedAt");
    verify(sources, never()).insertIgnore(any(KnowledgeSource.class));
  }

  @Test
  void rejectsManualWeiboImportAfterTheNinetyDayRetentionWindow() {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service(jobs, sources).submitWeibo("admin",
        new WeiboImportDto(DATASET_ID, "expired-post", "超过保留期限", null,
            LocalDateTime.now(java.time.ZoneOffset.UTC).minusDays(91).toString())))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("超过 90 天保留期限");
    verify(sources, never()).insertIgnore(any(KnowledgeSource.class));
  }

  @Test
  void queuesAuthorizedPostImagesAsDeduplicatedNinetyDaySources() {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    when(sources.selectOne(any(QueryWrapper.class))).thenReturn(null);
    when(sources.insertIgnore(any(KnowledgeSource.class))).thenReturn(1);
    LocalDateTime publishedAt = LocalDateTime.of(2026, 12, 1, 8, 30);

    var result = service(jobs, sources).enqueueAuthorizedWeibo("admin", DATASET_ID, "post-with-image",
        "带图微博正文", null, publishedAt, List.of("https://8.8.8.8/image.jpg"));

    assertThat(result).containsEntry("imageAcceptedCount", 1).containsEntry("imageDuplicateCount", 0);
    ArgumentCaptor<KnowledgeSource> sourceCaptor = ArgumentCaptor.forClass(KnowledgeSource.class);
    verify(sources, org.mockito.Mockito.times(2)).insertIgnore(sourceCaptor.capture());
    assertThat(sourceCaptor.getAllValues()).extracting(KnowledgeSource::getSourceType)
        .containsExactly("WEIBO", "WEIBO_IMAGE");
    assertThat(sourceCaptor.getAllValues().get(1).getExpiresAt()).isEqualTo(publishedAt.plusDays(90));
    ArgumentCaptor<KnowledgeIngestionJob> jobCaptor = ArgumentCaptor.forClass(KnowledgeIngestionJob.class);
    verify(jobs, org.mockito.Mockito.times(2)).insert(jobCaptor.capture());
    assertThat(jobCaptor.getAllValues().get(1).getSourceUrl()).isEqualTo("https://8.8.8.8/image.jpg");
  }

  private KnowledgeIngestionService service(KnowledgeIngestionJobMapper jobs, KnowledgeSourceMapper sources) {
    return new KnowledgeIngestionService(jobs, sources, mock(DifyKnowledgeClient.class), mock(ImageOcrClient.class),
        mock(DifyImageCaptionClient.class), mock(RabbitTemplate.class), WebClient.builder(), new ObjectMapper(),
        "target/knowledge-test-uploads", 50_000_000, 10_000_000);
  }
}
