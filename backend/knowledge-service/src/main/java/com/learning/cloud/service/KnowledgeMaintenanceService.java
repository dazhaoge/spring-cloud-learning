package com.learning.cloud.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.learning.cloud.client.AuthorizedWeiboApiClient;
import com.learning.cloud.client.AuthorizedWeiboApiClient.WeiboPage;
import com.learning.cloud.client.AuthorizedWeiboApiClient.WeiboPost;
import com.learning.cloud.config.KnowledgeQueueConfig;
import com.learning.cloud.entity.KnowledgeIngestionJob;
import com.learning.cloud.entity.KnowledgeSource;
import com.learning.cloud.entity.WeiboSyncJob;
import com.learning.cloud.mapper.KnowledgeIngestionJobMapper;
import com.learning.cloud.mapper.KnowledgeSourceMapper;
import com.learning.cloud.mapper.WeiboSyncJobMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Durable monthly Weibo sync runs in RabbitMQ; MySQL stores progress so retries can resume safely. */
@Service
public class KnowledgeMaintenanceService {
  private static final Logger log = LoggerFactory.getLogger(KnowledgeMaintenanceService.class);
  private final KnowledgeIngestionService ingestion;
  private final KnowledgeIngestionJobMapper ingestionJobs;
  private final KnowledgeSourceMapper sources;
  private final WeiboSyncJobMapper syncJobs;
  private final DifyKnowledgeClient dify;
  private final RabbitTemplate rabbit;
  private final AuthorizedWeiboApiClient weiboApi;
  private final String weiboProvider;
  private final String apiUrl;
  private final String accessToken;
  private final String datasetId;
  private final int maxPages;

  public KnowledgeMaintenanceService(KnowledgeIngestionService ingestion, KnowledgeIngestionJobMapper ingestionJobs,
      KnowledgeSourceMapper sources, WeiboSyncJobMapper syncJobs, DifyKnowledgeClient dify, RabbitTemplate rabbit,
      AuthorizedWeiboApiClient weiboApi,
      @Value("${app.weibo.provider:official-cli}") String weiboProvider,
      @Value("${app.weibo.api-url:}") String apiUrl,
      @Value("${app.weibo.access-token:}") String accessToken,
      @Value("${app.weibo.dataset-id:}") String datasetId,
      @Value("${app.weibo.max-pages:100}") int maxPages) {
    this.ingestion = ingestion;
    this.ingestionJobs = ingestionJobs;
    this.sources = sources;
    this.syncJobs = syncJobs;
    this.dify = dify;
    this.rabbit = rabbit;
    this.weiboApi = weiboApi;
    this.weiboProvider = weiboProvider;
    this.apiUrl = apiUrl;
    this.accessToken = accessToken;
    this.datasetId = datasetId;
    this.maxPages = Math.max(1, maxPages);
  }

  /** Manual requests only create a durable job and return; no Weibo HTTP call blocks the gateway. */
  @Transactional
  public Map<String, Object> submitWeiboSync(String owner) {
    requireConfiguration();
    SyncWindow window = previousCompletedMonth();
    return enqueueSync(owner, window.since(), window.until());
  }

  /** Requeue the exact failed window from its last completed page; source deduplication makes page replay safe. */
  @Transactional
  public Map<String, Object> retryWeiboSync(String jobId) {
    requireConfiguration();
    WeiboSyncJob job = syncJobs.selectById(jobId);
    if (job == null || !datasetId.equals(job.getDatasetId())) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.NOT_FOUND, "微博同步任务不存在");
    }
    dify.requireManagedDataset(job.getDatasetId());
    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
    int requeued = syncJobs.update(null, new UpdateWrapper<WeiboSyncJob>().eq("id", jobId)
        .eq("status", "FAILED").set("status", "QUEUED").set("error_message", null).set("updated_at", now));
    if (requeued == 0) {
      WeiboSyncJob current = syncJobs.selectById(jobId);
      if (current != null && List.of("QUEUED", "PROCESSING").contains(current.getStatus())) {
        return toJobMap(current);
      }
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT, "只有失败的微博同步任务可以重试");
    }
    job.setStatus("QUEUED");
    job.setErrorMessage(null);
    job.setUpdatedAt(now);
    publishAfterCommit(jobId);
    return toJobMap(job);
  }

  /** A fixed monthly window makes scheduler retries and multi-replica triggers idempotent. */
  @Scheduled(cron = "${app.weibo.sync-cron:0 0 3 1 * *}", zone = "UTC")
  public void scheduledWeiboSync() {
    if (!isWeiboSyncConfigured()) return;
    SyncWindow window = previousCompletedMonth();
    enqueueSync("system-weibo", window.since(), window.until());
  }

  /** Manual and scheduled runs share a closed calendar-month window and therefore one sync_key. */
  private SyncWindow previousCompletedMonth() {
    LocalDate until = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
    return new SyncWindow(until.minusMonths(1), until);
  }

  /** Exposes configuration readiness only; never returns the Weibo token or endpoint. */
  public boolean isWeiboSyncConfigured() {
    boolean providerConfigured = "official-cli".equalsIgnoreCase(weiboProvider)
        ? weiboApi.isOfficialCliConfigured()
        : "rest-adapter".equalsIgnoreCase(weiboProvider) && !apiUrl.isBlank() && !accessToken.isBlank();
    return providerConfigured && !datasetId.isBlank() && dify.managesDataset(datasetId);
  }

  private Map<String, Object> enqueueSync(String owner, LocalDate since, LocalDate until) {
    dify.requireManagedDataset(datasetId);
    String key = datasetId + "|" + since + "|" + until;
    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
    WeiboSyncJob candidate = new WeiboSyncJob();
    candidate.setId(UUID.randomUUID().toString());
    candidate.setOwnerUsername(owner);
    candidate.setDatasetId(datasetId);
    candidate.setSyncKey(key);
    candidate.setSinceAt(since.atStartOfDay());
    candidate.setUntilAt(until.atStartOfDay());
    candidate.setCurrentPage(0);
    candidate.setAcceptedCount(0);
    candidate.setDuplicateCount(0);
    candidate.setStatus("QUEUED");
    candidate.setCreatedAt(now);
    candidate.setUpdatedAt(now);
    int inserted = syncJobs.insertIgnore(candidate);
    WeiboSyncJob job = inserted == 1 ? candidate : syncJobs.selectOne(
        new QueryWrapper<WeiboSyncJob>().eq("sync_key", key).last("LIMIT 1 FOR UPDATE"));
    if (job == null) throw new IllegalStateException("微博同步任务写入失败");
    boolean dispatch = inserted == 1;
    if (!dispatch && "FAILED".equals(job.getStatus())) {
      dispatch = syncJobs.update(null, new UpdateWrapper<WeiboSyncJob>().eq("id", job.getId())
          .eq("status", "FAILED").set("status", "QUEUED").set("error_message", null)
          .set("updated_at", now)) > 0;
      if (dispatch) job.setStatus("QUEUED");
    }
    if (dispatch) publishAfterCommit(job.getId());
    return toJobMap(job);
  }

  @RabbitListener(queues = KnowledgeQueueConfig.WEIBO_SYNC_QUEUE)
  public void processWeiboSync(Map<String, String> event) {
    String jobId = event.get("jobId");
    if (jobId == null || jobId.isBlank()) return;
    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
    int claimed = syncJobs.update(null, new UpdateWrapper<WeiboSyncJob>().eq("id", jobId)
        .in("status", "QUEUED", "FAILED").set("status", "PROCESSING")
        .set("error_message", null).set("updated_at", now));
    if (claimed == 0) return;
    WeiboSyncJob job = syncJobs.selectById(jobId);
    if (job == null) return;
    try {
      fetchAndEnqueue(job);
      job.setStatus("SUCCEEDED");
      job.setErrorMessage(null);
      job.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
      syncJobs.updateById(job);
    } catch (Exception error) {
      job.setStatus("FAILED");
      job.setErrorMessage(limit(error.getMessage(), 1900));
      job.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
      syncJobs.updateById(job);
      throw new IllegalStateException("微博增量同步失败，jobId=" + jobId, error);
    }
  }

  private void fetchAndEnqueue(WeiboSyncJob job) {
    int page = job.getCurrentPage() + 1;
    while (page <= maxPages) {
      WeiboPage pageResult = "official-cli".equalsIgnoreCase(weiboProvider)
          ? weiboApi.fetchOfficialCli(job.getSinceAt(), job.getUntilAt(), page, job.getCurrentCursor())
          : weiboApi.fetch(apiUrl, accessToken, job.getSinceAt(), job.getUntilAt(), page);
      int accepted = 0;
      int duplicates = 0;
      for (WeiboPost post : pageResult.posts()) {
        String id = post.id();
        String text = post.text();
        LocalDateTime publishedAt = post.publishedAt();
        LocalDateTime since = job.getSinceAt();
        LocalDateTime until = job.getUntilAt();
        if (publishedAt.isBefore(since) || !publishedAt.isBefore(until)) continue;
        String url = post.url().isBlank() ? null : post.url();
        Map<String, Object> result = post.imageUrls().isEmpty()
            ? ingestion.enqueueAuthorizedWeibo(job.getOwnerUsername(), job.getDatasetId(), id, text, url, publishedAt)
            : ingestion.enqueueAuthorizedWeibo(job.getOwnerUsername(), job.getDatasetId(), id, text, url,
                publishedAt, post.imageUrls());
        if ("DUPLICATE".equals(result.get("status"))) duplicates++; else accepted++;
        accepted += ((Number) result.getOrDefault("imageAcceptedCount", 0)).intValue();
        duplicates += ((Number) result.getOrDefault("imageDuplicateCount", 0)).intValue();
      }
      boolean hasMore = pageResult.hasMore();
      if (hasMore && page == maxPages) throw new IllegalStateException("微博同步超过最大页数 " + maxPages);
      job.setCurrentPage(page);
      job.setCurrentCursor(pageResult.hasMore() ? pageResult.nextCursor() : null);
      job.setAcceptedCount(job.getAcceptedCount() + accepted);
      job.setDuplicateCount(job.getDuplicateCount() + duplicates);
      job.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
      syncJobs.updateById(job);
      if (!hasMore) return;
      page++;
    }
  }

  public Map<String, Object> getWeiboSyncJob(String jobId) {
    // This endpoint is restricted to knowledge:sync (administrator) because a scheduler job
    // may have been created by the system account while a manual trigger shares its sync key.
    WeiboSyncJob job = syncJobs.selectById(jobId);
    if (job == null) throw new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.NOT_FOUND, "微博同步任务不存在");
    return toJobMap(job);
  }

  public Map<String, Object> getLatestWeiboSyncJob() {
    WeiboSyncJob job = syncJobs.selectOne(new QueryWrapper<WeiboSyncJob>()
        .eq("dataset_id", datasetId).orderByDesc("created_at").last("LIMIT 1"));
    if (job == null) throw new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.NOT_FOUND, "暂时没有微博同步任务");
    return toJobMap(job);
  }

  private Map<String, Object> toJobMap(WeiboSyncJob job) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("jobId", job.getId());
    result.put("id", job.getId());
    result.put("status", job.getStatus());
    result.put("sinceAt", job.getSinceAt());
    result.put("untilAt", job.getUntilAt());
    result.put("currentPage", job.getCurrentPage());
    result.put("acceptedCount", job.getAcceptedCount());
    result.put("duplicateCount", job.getDuplicateCount());
    result.put("errorMessage", job.getErrorMessage() == null ? "" : job.getErrorMessage());
    result.put("updatedAt", job.getUpdatedAt());
    return result;
  }

  private void publishAfterCommit(String jobId) {
    Runnable publish = () -> {
      try {
        rabbit.convertAndSend(KnowledgeQueueConfig.EXCHANGE, KnowledgeQueueConfig.WEIBO_SYNC_ROUTING_KEY,
            Map.of("jobId", jobId));
      } catch (Exception error) {
        log.warn("Weibo sync remains queued for dispatcher recovery; jobId={}", jobId, error);
      }
    };
    if (!TransactionSynchronizationManager.isSynchronizationActive()) { publish.run(); return; }
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override public void afterCommit() { publish.run(); }
    });
  }

  @Scheduled(fixedDelayString = "${app.knowledge.dispatch-retry-delay:30000}")
  public void republishStaleQueuedSyncJobs() {
    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
    LocalDateTime cutoff = now.minusSeconds(30);
    List<WeiboSyncJob> queued = syncJobs.selectList(new QueryWrapper<WeiboSyncJob>()
        .eq("status", "QUEUED").lt("updated_at", cutoff).orderByAsc("updated_at").last("LIMIT 50"));
    for (WeiboSyncJob job : queued) {
      publishAfterCommit(job.getId());
      job.setUpdatedAt(now);
      syncJobs.updateById(job);
    }
  }

  /** Recover jobs whose consumer died after claiming them; conditional updates make replicas race-safe. */
  @Scheduled(fixedDelayString = "${app.knowledge.dispatch-retry-delay:30000}")
  public void recoverAbandonedSyncJobs() {
    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
    LocalDateTime leaseExpiredAt = now.minusMinutes(10);
    List<WeiboSyncJob> abandoned = syncJobs.selectList(new QueryWrapper<WeiboSyncJob>()
        .eq("status", "PROCESSING").lt("updated_at", leaseExpiredAt)
        .orderByAsc("updated_at").last("LIMIT 50"));
    for (WeiboSyncJob job : abandoned) {
      int recovered = syncJobs.update(null, new UpdateWrapper<WeiboSyncJob>().eq("id", job.getId())
          .eq("status", "PROCESSING").lt("updated_at", leaseExpiredAt)
          .set("status", "QUEUED").set("error_message", null).set("updated_at", now));
      if (recovered == 0) continue;
      log.warn("Recovered abandoned Weibo sync job; jobId={}, lastPage={}", job.getId(), job.getCurrentPage());
      publishAfterCommit(job.getId());
    }
  }

  @Scheduled(fixedDelayString = "${app.knowledge.index-poll-delay:30000}")
  public void reconcileIndexing() {
    List<KnowledgeIngestionJob> indexing = ingestionJobs.selectList(new QueryWrapper<KnowledgeIngestionJob>()
        .eq("status", "INDEXING").isNotNull("dify_batch_id").last("LIMIT 30"));
    for (KnowledgeIngestionJob job : indexing) {
      try {
        if (dify.isIndexing(job.getDatasetId(), job.getDifyBatchId())) continue;
        job.setStatus("SUCCEEDED"); job.setUpdatedAt(LocalDateTime.now()); ingestionJobs.updateById(job);
        KnowledgeSource source = sources.selectById(job.getSourceId());
        if (source != null) { source.setStatus("SUCCEEDED"); sources.updateById(source); }
      } catch (Exception error) {
        log.warn("Unable to reconcile Dify indexing state; jobId={}", job.getId(), error);
      }
    }
  }

  @Scheduled(cron = "${app.knowledge.weibo-retention-cron:0 30 3 * * *}", zone = "UTC")
  public void purgeExpiredWeibo() {
    List<KnowledgeSource> expired = sources.selectList(new QueryWrapper<KnowledgeSource>()
        .in("source_type", "WEIBO", "WEIBO_IMAGE").isNotNull("expires_at")
        .le("expires_at", LocalDateTime.now(ZoneOffset.UTC))
        .in("status", "SUCCEEDED", "FAILED", "INDEXING", "DELETE_RETRY").last("LIMIT 100"));
    for (KnowledgeSource source : expired) {
      try {
        ingestionJobs.update(null, new UpdateWrapper<KnowledgeIngestionJob>().eq("source_id", source.getId())
            .in("status", "FAILED", "INDEXING").set("status", "EXPIRED")
            .set("updated_at", LocalDateTime.now(ZoneOffset.UTC)));
        if (source.getDifyDocumentId() != null && !source.getDifyDocumentId().isBlank()) {
          dify.deleteDocument(source.getDatasetId(), source.getDifyDocumentId());
        }
        sources.deleteById(source.getId());
      } catch (Exception error) {
        source.setStatus("DELETE_RETRY"); sources.updateById(source);
        log.warn("Expired Weibo source retained for delete retry; sourceId={}", source.getId(), error);
      }
    }
  }

  private void requireConfiguration() {
    if (!isWeiboSyncConfigured()) {
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
          "请配置已授权的微博来源（默认官方 CLI）、WEIBO_DATASET_ID，并将数据集加入 DIFY_DATASET_IDS");
    }
  }
  private String limit(String value, int max) {
    if (value == null) return "未知错误";
    return value.length() <= max ? value : value.substring(0, max);
  }

  private record SyncWindow(LocalDate since, LocalDate until) {}
}
