package com.learning.cloud.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import java.net.URLDecoder;
import com.learning.cloud.client.AuthorizedWeiboApiClient;
import com.learning.cloud.config.KnowledgeQueueConfig;
import com.learning.cloud.entity.KnowledgeIngestionJob;
import com.learning.cloud.entity.KnowledgeSource;
import com.learning.cloud.entity.WeiboSyncJob;
import com.learning.cloud.mapper.KnowledgeIngestionJobMapper;
import com.learning.cloud.mapper.KnowledgeSourceMapper;
import com.learning.cloud.mapper.WeiboSyncJobMapper;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import org.mockito.ArgumentCaptor;

class KnowledgeMaintenanceServiceTest {
  private static final String DATASET_ID = "00000000-0000-0000-0000-000000000001";

  @Test
  void schedulesMonthlyWeiboSyncOnFirstDayInUtc() throws NoSuchMethodException {
    Scheduled schedule = KnowledgeMaintenanceService.class.getMethod("scheduledWeiboSync")
        .getAnnotation(Scheduled.class);

    assertThat(schedule.cron()).isEqualTo("${app.weibo.sync-cron:0 0 3 1 * *}");
    assertThat(schedule.zone()).isEqualTo("UTC");
  }

  @Test
  void reportsWeiboSyncReadyOnlyWhenItsDatasetIsManaged() {
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    when(dify.managesDataset(DATASET_ID)).thenReturn(true);
    KnowledgeMaintenanceService service = service(mock(KnowledgeIngestionService.class),
        mock(KnowledgeIngestionJobMapper.class), mock(KnowledgeSourceMapper.class),
        mock(WeiboSyncJobMapper.class), dify, mock(RabbitTemplate.class), WebClient.builder());

    assertThat(service.isWeiboSyncConfigured()).isTrue();

    when(dify.managesDataset(DATASET_ID)).thenReturn(false);
    assertThat(service.isWeiboSyncConfigured()).isFalse();
  }

  @Test
  void recoversAbandonedProcessingSyncJobsWithAnAtomicLeaseUpdate() {
    WeiboSyncJobMapper syncJobs = mock(WeiboSyncJobMapper.class);
    RabbitTemplate rabbit = mock(RabbitTemplate.class);
    WeiboSyncJob abandoned = job("abandoned-job", LocalDateTime.now(ZoneOffset.UTC).minusDays(35),
        LocalDateTime.now(ZoneOffset.UTC).minusDays(5));
    abandoned.setStatus("PROCESSING");
    abandoned.setCurrentPage(4);
    when(syncJobs.selectList(any(QueryWrapper.class))).thenReturn(List.of(abandoned));
    when(syncJobs.update(any(), any())).thenReturn(1);
    KnowledgeMaintenanceService service = service(mock(KnowledgeIngestionService.class),
        mock(KnowledgeIngestionJobMapper.class), mock(KnowledgeSourceMapper.class), syncJobs,
        mock(DifyKnowledgeClient.class), rabbit, WebClient.builder());

    service.recoverAbandonedSyncJobs();

    ArgumentCaptor<UpdateWrapper<WeiboSyncJob>> updateCaptor = ArgumentCaptor.forClass(UpdateWrapper.class);
    verify(syncJobs).update(isNull(), updateCaptor.capture());
    assertThat(updateCaptor.getValue().getSqlSegment()).contains("status", "updated_at");
    assertThat(updateCaptor.getValue().getParamNameValuePairs().values())
        .contains("PROCESSING", "QUEUED");
    verify(rabbit).convertAndSend(eq(KnowledgeQueueConfig.EXCHANGE),
        eq(KnowledgeQueueConfig.WEIBO_SYNC_ROUTING_KEY), eq(Map.of("jobId", "abandoned-job")));
  }

  @Test
  void returnsPersistedJobImmediatelyAndPublishesAfterSubmission() {
    WeiboSyncJobMapper syncJobs = mock(WeiboSyncJobMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    RabbitTemplate rabbit = mock(RabbitTemplate.class);
    when(syncJobs.insertIgnore(any(WeiboSyncJob.class))).thenAnswer(invocation -> {
      WeiboSyncJob job = invocation.getArgument(0);
      assertThat(job.getStatus()).isEqualTo("QUEUED");
      return 1;
    });
    KnowledgeMaintenanceService service = service(mock(KnowledgeIngestionService.class),
        mock(KnowledgeIngestionJobMapper.class), mock(KnowledgeSourceMapper.class), syncJobs,
        dify, rabbit, WebClient.builder());

    Map<String, Object> response = service.submitWeiboSync("admin");

    assertThat(response).containsEntry("status", "QUEUED").containsKey("jobId");
    ArgumentCaptor<WeiboSyncJob> capturedJob = ArgumentCaptor.forClass(WeiboSyncJob.class);
    verify(syncJobs).insertIgnore(capturedJob.capture());
    LocalDate currentMonthStart = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
    assertThat(capturedJob.getValue().getUntilAt()).isEqualTo(currentMonthStart.atStartOfDay());
    assertThat(capturedJob.getValue().getSinceAt()).isEqualTo(currentMonthStart.minusMonths(1).atStartOfDay());
    verify(rabbit).convertAndSend(eq(KnowledgeQueueConfig.EXCHANGE),
        eq(KnowledgeQueueConfig.WEIBO_SYNC_ROUTING_KEY), any(Map.class));
    verify(dify).requireManagedDataset(DATASET_ID);
  }

  @Test
  void manualAndScheduledRunsCoalesceIntoOneMonthlyJob() {
    WeiboSyncJobMapper syncJobs = mock(WeiboSyncJobMapper.class);
    RabbitTemplate rabbit = mock(RabbitTemplate.class);
    AtomicReference<WeiboSyncJob> stored = new AtomicReference<>();
    when(syncJobs.insertIgnore(any(WeiboSyncJob.class))).thenAnswer(invocation -> {
      WeiboSyncJob candidate = invocation.getArgument(0);
      if (stored.compareAndSet(null, candidate)) return 1;
      return 0;
    });
    when(syncJobs.selectOne(any(QueryWrapper.class))).thenAnswer(invocation -> stored.get());
    KnowledgeMaintenanceService service = service(mock(KnowledgeIngestionService.class),
        mock(KnowledgeIngestionJobMapper.class), mock(KnowledgeSourceMapper.class), syncJobs,
        mock(DifyKnowledgeClient.class), rabbit, WebClient.builder());

    service.submitWeiboSync("admin");
    service.scheduledWeiboSync();

    LocalDate currentMonthStart = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
    assertThat(stored.get().getSyncKey()).isEqualTo(DATASET_ID + "|"
        + currentMonthStart.minusMonths(1) + "|" + currentMonthStart);
    verify(syncJobs, org.mockito.Mockito.times(2)).insertIgnore(any(WeiboSyncJob.class));
    verify(rabbit).convertAndSend(eq(KnowledgeQueueConfig.EXCHANGE),
        eq(KnowledgeQueueConfig.WEIBO_SYNC_ROUTING_KEY), eq(Map.of("jobId", stored.get().getId())));
  }

  @Test
  void workerPersistsPageProgressAndCountsDuplicates() {
    AtomicReference<URI> requestedUri = new AtomicReference<>();
    String body = """
        {"statuses":[
          {"idstr":"duplicate-post","text_raw":"已导入","created_at":"Fri Dec 4 08:30:00 +0800 2026"},
          {"idstr":"new-post","text_raw":"新内容","created_at":"Fri Dec 4 08:30:00 +0800 2026","scheme":"https://weibo.com/new-post","images":["https://8.8.8.8/image.jpg"]}
        ],"next_cursor":0}
        """;
    ExchangeFunction exchange = request -> {
      requestedUri.set(request.url());
      return Mono.just(ClientResponse.create(HttpStatus.OK).header("Content-Type", "application/json").body(body).build());
    };
    KnowledgeIngestionService ingestion = mock(KnowledgeIngestionService.class);
    when(ingestion.enqueueAuthorizedWeibo(eq("admin"), eq(DATASET_ID), eq("duplicate-post"), anyString(),
        isNull(), eq(LocalDateTime.of(2026, 12, 4, 0, 30)))).thenReturn(Map.of("status", "DUPLICATE"));
    when(ingestion.enqueueAuthorizedWeibo(eq("admin"), eq(DATASET_ID), eq("new-post"), anyString(),
        eq("https://weibo.com/new-post"), eq(LocalDateTime.of(2026, 12, 4, 0, 30)), anyList()))
        .thenReturn(Map.of("status", "QUEUED", "imageAcceptedCount", 1, "imageDuplicateCount", 0));

    WeiboSyncJob job = job("job-1", LocalDateTime.now().minusDays(30), LocalDateTime.now());
    WeiboSyncJobMapper syncJobs = mock(WeiboSyncJobMapper.class);
    when(syncJobs.update(any(), any())).thenReturn(1);
    when(syncJobs.selectById("job-1")).thenReturn(job);
    KnowledgeMaintenanceService service = service(ingestion, mock(KnowledgeIngestionJobMapper.class),
        mock(KnowledgeSourceMapper.class), syncJobs, mock(DifyKnowledgeClient.class), mock(RabbitTemplate.class),
        WebClient.builder().exchangeFunction(exchange));

    service.processWeiboSync(Map.of("jobId", "job-1"));

    assertThat(job.getStatus()).isEqualTo("SUCCEEDED");
    assertThat(job.getCurrentPage()).isEqualTo(1);
    assertThat(job.getAcceptedCount()).isEqualTo(2);
    assertThat(job.getDuplicateCount()).isEqualTo(1);
    var query = UriComponentsBuilder.fromUri(requestedUri.get()).build().getQueryParams();
    assertThat(query.getFirst("page")).isEqualTo("1");
    assertThat(URLDecoder.decode(query.getFirst("since"), StandardCharsets.UTF_8)).isEqualTo(job.getSinceAt().toString());
    assertThat(URLDecoder.decode(query.getFirst("until"), StandardCharsets.UTF_8)).isEqualTo(job.getUntilAt().toString());
    verify(ingestion).enqueueAuthorizedWeibo(eq("admin"), eq(DATASET_ID), eq("duplicate-post"), anyString(),
        isNull(), eq(LocalDateTime.of(2026, 12, 4, 0, 30)));
    verify(ingestion).enqueueAuthorizedWeibo(eq("admin"), eq(DATASET_ID), eq("new-post"), anyString(),
        eq("https://weibo.com/new-post"), eq(LocalDateTime.of(2026, 12, 4, 0, 30)),
        eq(List.of("https://8.8.8.8/image.jpg")));
  }

  @Test
  void rejectsProviderPostsWithoutCreatedAtSoRetentionCannotBeGuessed() {
    String body = """
        {"statuses":[{"idstr":"post-without-date","text_raw":"没有发布时间"}],"next_cursor":0}
        """;
    ExchangeFunction exchange = request -> Mono.just(ClientResponse.create(HttpStatus.OK)
        .header("Content-Type", "application/json").body(body).build());
    KnowledgeIngestionService ingestion = mock(KnowledgeIngestionService.class);
    WeiboSyncJob job = job("job-no-date", LocalDateTime.of(2026, 12, 1, 0, 0),
        LocalDateTime.of(2027, 1, 1, 0, 0));
    WeiboSyncJobMapper syncJobs = mock(WeiboSyncJobMapper.class);
    when(syncJobs.update(any(), any())).thenReturn(1);
    when(syncJobs.selectById("job-no-date")).thenReturn(job);
    KnowledgeMaintenanceService service = service(ingestion, mock(KnowledgeIngestionJobMapper.class),
        mock(KnowledgeSourceMapper.class), syncJobs, mock(DifyKnowledgeClient.class), mock(RabbitTemplate.class),
        WebClient.builder().exchangeFunction(exchange));

    assertThatThrownBy(() -> service.processWeiboSync(Map.of("jobId", "job-no-date")))
        .isInstanceOf(IllegalStateException.class)
        .hasStackTraceContaining("缺少有效 created_at");
    assertThat(job.getStatus()).isEqualTo("FAILED");
    verify(ingestion, never()).enqueueAuthorizedWeibo(anyString(), anyString(), anyString(), anyString(),
        any(), any());
  }

  @Test
  void keepsExpiredSourceWhenDifyDeletionFailsSoCleanupCanRetry() {
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    KnowledgeSource expired = new KnowledgeSource();
    expired.setId("source-1");
    expired.setDatasetId(DATASET_ID);
    expired.setDifyDocumentId("document-1");
    expired.setStatus("INDEXING");
    when(sources.selectList(any(QueryWrapper.class))).thenReturn(List.of(expired));
    when(dify.deleteDocument(DATASET_ID, "document-1")).thenThrow(new IllegalStateException("Dify unavailable"));

    KnowledgeIngestionJobMapper ingestionJobs = mock(KnowledgeIngestionJobMapper.class);
    service(mock(KnowledgeIngestionService.class), ingestionJobs, sources,
        mock(WeiboSyncJobMapper.class), dify, mock(RabbitTemplate.class), WebClient.builder()).purgeExpiredWeibo();

    assertThat(expired.getStatus()).isEqualTo("DELETE_RETRY");
    org.mockito.ArgumentCaptor<QueryWrapper<KnowledgeSource>> queryCaptor =
        org.mockito.ArgumentCaptor.forClass(QueryWrapper.class);
    verify(sources).selectList(queryCaptor.capture());
    assertThat(queryCaptor.getValue().getSqlSegment()).contains("source_type IN");
    assertThat(queryCaptor.getValue().getParamNameValuePairs().values())
        .contains("WEIBO", "WEIBO_IMAGE", "FAILED", "INDEXING");
    verify(sources).updateById(expired);
    verify(sources, never()).deleteById("source-1");
    ArgumentCaptor<UpdateWrapper<KnowledgeIngestionJob>> jobUpdateCaptor =
        ArgumentCaptor.forClass(UpdateWrapper.class);
    verify(ingestionJobs).update(isNull(), jobUpdateCaptor.capture());
    assertThat(jobUpdateCaptor.getValue().getSqlSegment()).contains("source_id", "status");
    assertThat(jobUpdateCaptor.getValue().getParamNameValuePairs().values())
        .contains("source-1", "FAILED", "INDEXING", "EXPIRED");
  }

  @Test
  void marksSyncFailedAndLeavesLastCompletedPageWhenPageLimitIsReached() {
    AtomicReference<URI> requestedUri = new AtomicReference<>();
    ExchangeFunction exchange = request -> {
      requestedUri.set(request.url());
      return Mono.just(ClientResponse.create(HttpStatus.OK).header("Content-Type", "application/json")
          .body("{\"data\":[],\"has_more\":true}").build());
    };
    WeiboSyncJob job = job("job-1", LocalDateTime.now().minusDays(30), LocalDateTime.now());
    WeiboSyncJobMapper syncJobs = mock(WeiboSyncJobMapper.class);
    when(syncJobs.update(any(), any())).thenReturn(1);
    when(syncJobs.selectById("job-1")).thenReturn(job);
    KnowledgeMaintenanceService service = service(mock(KnowledgeIngestionService.class),
        mock(KnowledgeIngestionJobMapper.class), mock(KnowledgeSourceMapper.class), syncJobs,
        mock(DifyKnowledgeClient.class), mock(RabbitTemplate.class), WebClient.builder().exchangeFunction(exchange), 1);

    assertThatThrownBy(() -> service.processWeiboSync(Map.of("jobId", "job-1")))
        .isInstanceOf(IllegalStateException.class).hasCauseInstanceOf(IllegalStateException.class)
        .hasStackTraceContaining("超过最大页数 1");
    assertThat(job.getStatus()).isEqualTo("FAILED");
    assertThat(job.getCurrentPage()).isZero();
    assertThat(UriComponentsBuilder.fromUri(requestedUri.get()).build().getQueryParams().getFirst("page"))
        .isEqualTo("1");
  }

  @Test
  void retriesFailedSyncFromLastCompletedPageWithoutResettingItsWindowOrCounts() {
    WeiboSyncJobMapper syncJobs = mock(WeiboSyncJobMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    RabbitTemplate rabbit = mock(RabbitTemplate.class);
    WeiboSyncJob job = job("failed-month", LocalDateTime.of(2026, 11, 1, 0, 0),
        LocalDateTime.of(2026, 12, 1, 0, 0));
    job.setStatus("FAILED");
    job.setCurrentPage(7);
    job.setAcceptedCount(42);
    job.setDuplicateCount(8);
    job.setErrorMessage("provider unavailable");
    when(syncJobs.selectById("failed-month")).thenReturn(job);
    when(syncJobs.update(any(), any())).thenReturn(1);
    KnowledgeMaintenanceService service = service(mock(KnowledgeIngestionService.class),
        mock(KnowledgeIngestionJobMapper.class), mock(KnowledgeSourceMapper.class), syncJobs,
        dify, rabbit, WebClient.builder());

    Map<String, Object> response = service.retryWeiboSync("failed-month");

    assertThat(response).containsEntry("status", "QUEUED").containsEntry("currentPage", 7)
        .containsEntry("acceptedCount", 42).containsEntry("duplicateCount", 8)
        .containsEntry("sinceAt", LocalDateTime.of(2026, 11, 1, 0, 0))
        .containsEntry("untilAt", LocalDateTime.of(2026, 12, 1, 0, 0));
    assertThat(job.getErrorMessage()).isNull();
    ArgumentCaptor<UpdateWrapper<WeiboSyncJob>> updateCaptor = ArgumentCaptor.forClass(UpdateWrapper.class);
    verify(syncJobs).update(isNull(), updateCaptor.capture());
    assertThat(updateCaptor.getValue().getSqlSegment()).contains("status");
    assertThat(updateCaptor.getValue().getParamNameValuePairs().values()).contains("FAILED");
    verify(dify).requireManagedDataset(DATASET_ID);
    verify(rabbit).convertAndSend(eq(KnowledgeQueueConfig.EXCHANGE),
        eq(KnowledgeQueueConfig.WEIBO_SYNC_ROUTING_KEY), eq(Map.of("jobId", "failed-month")));
  }

  private WeiboSyncJob job(String id, LocalDateTime since, LocalDateTime until) {
    WeiboSyncJob job = new WeiboSyncJob();
    job.setId(id); job.setOwnerUsername("admin"); job.setDatasetId(DATASET_ID);
    job.setSinceAt(since); job.setUntilAt(until); job.setStatus("QUEUED");
    return job;
  }

  private KnowledgeMaintenanceService service(KnowledgeIngestionService ingestion,
      KnowledgeIngestionJobMapper ingestionJobs, KnowledgeSourceMapper sources, WeiboSyncJobMapper syncJobs,
      DifyKnowledgeClient dify, RabbitTemplate rabbit, WebClient.Builder builder) {
    return service(ingestion, ingestionJobs, sources, syncJobs, dify, rabbit, builder, 100);
  }

  private KnowledgeMaintenanceService service(KnowledgeIngestionService ingestion,
      KnowledgeIngestionJobMapper ingestionJobs, KnowledgeSourceMapper sources, WeiboSyncJobMapper syncJobs,
      DifyKnowledgeClient dify, RabbitTemplate rabbit, WebClient.Builder builder, int maxPages) {
    when(dify.managesDataset(DATASET_ID)).thenReturn(true);
    return new KnowledgeMaintenanceService(ingestion, ingestionJobs, sources, syncJobs, dify, rabbit,
        new AuthorizedWeiboApiClient(builder), "rest-adapter", "https://weibo.example/api/posts", "test-token",
        DATASET_ID, maxPages);
  }
}
