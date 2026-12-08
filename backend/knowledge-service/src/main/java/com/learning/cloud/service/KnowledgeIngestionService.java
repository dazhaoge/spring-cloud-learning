package com.learning.cloud.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.api.PageQuery;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.config.KnowledgeQueueConfig;
import com.learning.cloud.dto.WebsiteImportDto;
import com.learning.cloud.dto.WeiboImportDto;
import com.learning.cloud.entity.KnowledgeIngestionJob;
import com.learning.cloud.entity.KnowledgeSource;
import com.learning.cloud.mapper.KnowledgeIngestionJobMapper;
import com.learning.cloud.mapper.KnowledgeSourceMapper;
import com.learning.cloud.vo.KnowledgeSourceVo;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jsoup.Jsoup;
import org.jsoup.Connection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/** Async document ingestion: MySQL tracks job/source state, RabbitMQ isolates slow Dify indexing from HTTP. */
@Service
public class KnowledgeIngestionService {
  private static final Logger log = LoggerFactory.getLogger(KnowledgeIngestionService.class);
  private final long maxFileBytes;
  private final long maxOcrImageBytes;
  private static final int MAX_TEXT_CHARS = 200_000;
  private static final List<String> ALLOWED_EXTENSIONS = List.of(
      "pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "csv", "html", "htm", "png", "jpg", "jpeg", "gif", "webp");
  private final KnowledgeIngestionJobMapper jobs;
  private final KnowledgeSourceMapper sources;
  private final DifyKnowledgeClient dify;
  private final ImageOcrClient imageOcr;
  private final DifyImageCaptionClient imageCaption;
  private final RabbitTemplate rabbit;
  private final WebClient webClient;
  private final ObjectMapper json;
  private final Path uploadDirectory;

  public KnowledgeIngestionService(KnowledgeIngestionJobMapper jobs, KnowledgeSourceMapper sources,
      DifyKnowledgeClient dify, ImageOcrClient imageOcr, DifyImageCaptionClient imageCaption,
      RabbitTemplate rabbit, WebClient.Builder webClientBuilder, ObjectMapper json,
      @Value("${app.knowledge.upload-dir}") String uploadDirectory,
      @Value("${app.knowledge.max-file-size:52428800}") long maxFileBytes,
      @Value("${app.knowledge.ocr-max-image-size:10485760}") long maxOcrImageBytes) {
    this.jobs = jobs;
    this.sources = sources;
    this.dify = dify;
    this.imageOcr = imageOcr;
    this.imageCaption = imageCaption;
    this.rabbit = rabbit;
    this.json = json;
    this.uploadDirectory = Path.of(uploadDirectory).toAbsolutePath().normalize();
    this.maxFileBytes = Math.max(1, maxFileBytes);
    this.maxOcrImageBytes = Math.max(1, maxOcrImageBytes);
    this.webClient = webClientBuilder.clone()
        .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize((int) Math.min(Integer.MAX_VALUE, this.maxOcrImageBytes)))
        .build();
  }

  @Transactional
  public Map<String, Object> submitFile(String owner, String datasetId, MultipartFile file) {
    requireDataset(datasetId);
    if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择要上传的文件");
    if (file.getSize() > maxFileBytes) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
        "单个文件不能超过 " + (maxFileBytes / (1024 * 1024)) + " MB");
    String originalName = safeName(file.getOriginalFilename());
    String extension = extension(originalName);
    if (!ALLOWED_EXTENSIONS.contains(extension)) {
      throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "支持 PDF、Office、CSV、文本、HTML、PNG、JPG 和 GIF 文件");
    }
    if (isImage(extension) && file.getSize() > maxOcrImageBytes) {
      throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
          "图片 OCR 上传限制为 " + (maxOcrImageBytes / (1024 * 1024)) + " MB");
    }
    try {
      Files.createDirectories(uploadDirectory);
      String id = id();
      Path path = uploadDirectory.resolve(id + "." + extension).normalize();
      if (!path.startsWith(uploadDirectory)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件名无效");
      Files.copy(file.getInputStream(), path);
      return enqueue(owner, datasetId, "FILE", originalName, null, path.toString(), null,
          sha256(Files.readAllBytes(path)), id, null, LocalDateTime.now().plusDays(1));
    } catch (IOException error) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "无法暂存上传文件");
    }
  }

  @Transactional
  public Map<String, Object> submitWebsite(String owner, WebsiteImportDto request) {
    requireDataset(request.datasetId());
    URI uri = publicHttpUri(request.url());
    String canonical = uri.normalize().toASCIIString();
    String sourceId = id();
    return enqueue(owner, request.datasetId(), "WEB", canonical, canonical, null, null,
        sha256(canonical.getBytes(StandardCharsets.UTF_8)), sourceId, null, null);
  }

  @Transactional
  public Map<String, Object> submitWeibo(String owner, WeiboImportDto request) {
    requireDataset(request.datasetId());
    String postId = request.postId().trim();
    // knowledge_source's unique external_id index uses the first 191 characters.
    if (postId.length() > 191) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "微博 ID 不能超过 191 个字符");
    String text = request.text().trim();
    if (text.isEmpty() || text.length() > MAX_TEXT_CHARS) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "微博正文为空或超过 20 万字符");
    }
    LocalDateTime publishedAt = parseDate(request.publishedAt());
    if (publishedAt == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "微博资料必须提供有效的 publishedAt，才能执行时间窗筛选和 90 天清理");
    }
    if (!publishedAt.plusDays(90).isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "微博发布时间已超过 90 天保留期限，不能再导入");
    }
    String url = request.url() == null || request.url().isBlank() ? null : publicHttpUri(request.url()).toString();
    String sourceHash = sha256(text.getBytes(StandardCharsets.UTF_8));
    return enqueue(owner, request.datasetId(), "WEIBO", "微博 " + postId, url, null, text,
        sourceHash, postId, publishedAt, publishedAt.plusDays(90));
  }

  @Transactional
  public Map<String, Object> enqueueAuthorizedWeibo(String owner, String datasetId, String postId,
      String text, String url, LocalDateTime publishedAt) {
    return enqueueAuthorizedWeibo(owner, datasetId, postId, text, url, publishedAt, List.of());
  }

  @Transactional
  public Map<String, Object> enqueueAuthorizedWeibo(String owner, String datasetId, String postId,
      String text, String url, LocalDateTime publishedAt, List<String> imageUrls) {
    WeiboImportDto request = new WeiboImportDto(datasetId, postId, text, url,
        publishedAt.toString());
    Map<String, Object> postResult = submitWeibo(owner, request);
    int acceptedImages = 0;
    int duplicateImages = 0;
    if (imageUrls != null) {
      int imageNumber = 0;
      for (String value : imageUrls.stream().filter(image -> image != null && !image.isBlank()).distinct().limit(9).toList()) {
        imageNumber++;
        URI imageUri = publicHttpUri(value);
        String imageExternalId = "weibo-image:" + sha256((postId + "\n" + imageUri).getBytes(StandardCharsets.UTF_8));
        String imageName = "微博 " + limit(postId, 150) + " 图片 " + imageNumber;
        Map<String, Object> imageResult = enqueue(owner, datasetId, "WEIBO_IMAGE", imageName,
            imageUri.toString(), null, null, sha256(imageExternalId.getBytes(StandardCharsets.UTF_8)),
            imageExternalId, publishedAt, publishedAt.plusDays(90));
        if ("DUPLICATE".equals(imageResult.get("status"))) duplicateImages++; else acceptedImages++;
      }
    }
    return Map.of("jobId", postResult.get("jobId"), "sourceId", postResult.get("sourceId"),
        "status", postResult.get("status"), "imageAcceptedCount", acceptedImages,
        "imageDuplicateCount", duplicateImages);
  }

  public List<Map<String, Object>> listJobs(String owner, int limit) {
    return jobs.selectList(new QueryWrapper<KnowledgeIngestionJob>().eq("owner_username", owner)
        .orderByDesc("created_at").last("LIMIT " + Math.max(1, Math.min(100, limit)))).stream()
        .map(job -> Map.<String, Object>of("id", job.getId(), "sourceType", job.getSourceType(),
            "sourceName", job.getSourceName(), "status", job.getStatus(), "createdAt", job.getCreatedAt(),
            "updatedAt", job.getUpdatedAt(), "errorMessage", job.getErrorMessage() == null ? "" : job.getErrorMessage()))
        .toList();
  }

  /** List indexed source metadata for one server-allowlisted Dify dataset. */
  public PageResult<KnowledgeSourceVo> listSources(String datasetId, int page, int size) {
    dify.requireManagedDataset(datasetId);
    PageQuery query = PageQuery.of(page, size);
    Long total = sources.selectCount(new QueryWrapper<KnowledgeSource>().eq("dataset_id", datasetId));
    long offset = (long) (query.page() - 1) * query.size();
    List<KnowledgeSourceVo> items = sources.selectList(new QueryWrapper<KnowledgeSource>()
        .select("id", "dataset_id", "source_type", "title", "canonical_url", "published_at",
            "imported_at", "expires_at", "status")
        .eq("dataset_id", datasetId).orderByDesc("imported_at")
        .last("LIMIT " + query.size() + " OFFSET " + offset)).stream()
        .map(source -> new KnowledgeSourceVo(source.getId(), source.getDatasetId(), source.getSourceType(),
            source.getTitle(), source.getCanonicalUrl(), source.getPublishedAt(), source.getImportedAt(),
            source.getExpiresAt(), source.getStatus()))
        .toList();
    return PageResult.of(items, total == null ? 0 : total, query);
  }

  public Map<String, Object> getJob(String owner, String jobId) {
    KnowledgeIngestionJob job = jobs.selectOne(new QueryWrapper<KnowledgeIngestionJob>()
        .eq("owner_username", owner).eq("id", jobId));
    if (job == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "导入任务不存在");
    return Map.of("id", job.getId(), "sourceType", job.getSourceType(), "sourceName", job.getSourceName(),
        "status", job.getStatus(), "createdAt", job.getCreatedAt(), "updatedAt", job.getUpdatedAt(),
        "errorMessage", job.getErrorMessage() == null ? "" : job.getErrorMessage());
  }

  @RabbitListener(queues = KnowledgeQueueConfig.QUEUE)
  public void process(Map<String, String> event) {
    String jobId = event.get("jobId");
    if (jobId == null || jobId.isBlank()) return;
    LocalDateTime claimedAt = LocalDateTime.now();
    int claimed = jobs.update(null, new UpdateWrapper<KnowledgeIngestionJob>().eq("id", jobId)
        .in("status", "QUEUED", "FAILED").set("status", "PROCESSING")
        .set("error_message", null).set("updated_at", claimedAt));
    if (claimed == 0) return; // 同一任务即使重复投递，也只有一个消费者能取得处理权。
    KnowledgeIngestionJob job = jobs.selectById(jobId);
    if (job == null) return;
    try {
      JsonNode result;
      if ("FILE".equals(job.getSourceType())) {
        Path path = Path.of(job.getStoragePath()).toAbsolutePath().normalize();
        if (!path.startsWith(uploadDirectory) || !Files.isRegularFile(path)) throw new IOException("暂存文件不存在");
        String extension = extension(job.getSourceName());
        if (isImage(extension)) {
          result = indexImage(job, path);
        } else {
          result = dify.createByFile(job.getDatasetId(), path, job.getSourceName());
        }
      } else if ("WEIBO_IMAGE".equals(job.getSourceType())) {
        Path image = downloadWeiboImage(job.getSourceUrl());
        try {
          result = indexImage(job, image);
        } finally {
          deleteQuietly(image);
        }
      } else {
        String text = "WEB".equals(job.getSourceType()) ? fetchWebPage(job.getSourceUrl()) : job.getContentText();
        if (text == null || text.isBlank()) throw new IllegalArgumentException("来源没有可索引的正文");
        if (text.length() > MAX_TEXT_CHARS) text = text.substring(0, MAX_TEXT_CHARS);
        result = dify.createByText(job.getDatasetId(), job.getSourceName(), text);
      }
      String documentId = result.path("document").path("id").asText("");
      String batchId = result.path("batch").asText("");
      if (documentId.isBlank()) throw new IllegalStateException("Dify 未返回文档 ID");
      if (job.getStoragePath() != null) Files.deleteIfExists(Path.of(job.getStoragePath()));
      job.setDifyDocumentId(documentId);
      job.setDifyBatchId(batchId);
      job.setStatus("INDEXING");
      job.setContentText(null);
      job.setStoragePath(null);
      job.setUpdatedAt(LocalDateTime.now());
      jobs.updateById(job);
      KnowledgeSource source = sources.selectById(job.getSourceId());
      source.setDifyDocumentId(documentId);
      source.setStatus("INDEXING");
      sources.updateById(source);
    } catch (Exception error) {
      job.setStatus("FAILED");
      job.setErrorMessage(limit(error.getMessage(), 1900));
      job.setUpdatedAt(LocalDateTime.now());
      jobs.updateById(job);
      KnowledgeSource source = sources.selectById(job.getSourceId());
      if (source != null) {
        source.setStatus("FAILED");
        sources.updateById(source);
      }
      throw new IllegalStateException("知识导入任务失败，jobId=" + jobId, error);
    }
  }

  private JsonNode indexImage(KnowledgeIngestionJob job, Path image) throws IOException {
    String extracted = "";
    try {
      extracted = imageOcr.extract(image);
    } catch (Exception error) {
      log.warn("Image OCR failed; vision caption may still index the image, jobId={}", job.getId());
    }
    String caption = "";
    if (imageCaption.isConfigured()) {
      try {
        String imageName = job.getSourceName();
        if (!isImage(extension(imageName))) imageName += "." + extension(image.getFileName().toString());
        caption = imageCaption.describe(image, imageName);
      } catch (Exception error) {
        if (extracted.isBlank()) throw error;
        log.warn("Image caption failed; indexing OCR text only, jobId={}", job.getId());
      }
    }
    if (extracted.isBlank() && caption.isBlank()) {
      throw new IllegalArgumentException(imageCaption.isConfigured()
          ? "图片 OCR 与视觉识别均未生成可索引内容"
          : "图片中没有识别到可索引的文字；配置 DIFY_CHAT_API_KEY 后可启用视觉识别");
    }
    StringBuilder indexedText = new StringBuilder("图片索引内容\n原始文件：").append(job.getSourceName());
    if (!extracted.isBlank()) indexedText.append("\n\n图片 OCR 识别文字：\n").append(extracted);
    if (!caption.isBlank()) indexedText.append("\n\n图片视觉描述：\n").append(caption);
    return dify.createByText(job.getDatasetId(), job.getSourceName(), indexedText.toString());
  }

  private Path downloadWeiboImage(String value) throws IOException {
    URI uri = publicHttpUri(value);
    DownloadedImage downloaded = webClient.get().uri(uri).header("User-Agent", "SpringCloudLearningKnowledgeBot/1.0")
        .exchangeToMono(response -> {
          if (!response.statusCode().is2xxSuccessful()) {
            return response.createException().flatMap(Mono::error);
          }
          String type = response.headers().contentType().map(MediaType::toString)
              .orElse("").toLowerCase(java.util.Locale.ROOT);
          long contentLength = response.headers().contentLength().orElse(-1);
          if (!type.startsWith("image/") || contentLength > maxOcrImageBytes) {
            return Mono.error(new IOException("微博附件不是受限大小内的图片"));
          }
          return response.bodyToMono(byte[].class).map(bytes -> new DownloadedImage(type, bytes));
        }).block(Duration.ofSeconds(12));
    if (downloaded == null) throw new IOException("微博图片下载返回空响应");
    String contentType = downloaded.contentType();
    if (!contentType.startsWith("image/")) throw new IOException("微博附件响应不是图片");
    byte[] bytes = downloaded.bytes();
    if (bytes.length == 0 || bytes.length > maxOcrImageBytes || !hasSupportedImageSignature(bytes)) {
      throw new IOException("微博图片为空、超出大小限制或格式无效");
    }
    String extension = switch (contentType.split(";", 2)[0].trim()) {
      case "image/png" -> "png";
      case "image/jpeg" -> "jpg";
      case "image/gif" -> "gif";
      case "image/webp" -> "webp";
      default -> throw new IOException("微博图片格式不在支持范围内");
    };
    Files.createDirectories(uploadDirectory);
    Path image = uploadDirectory.resolve(id() + "." + extension).normalize();
    if (!image.startsWith(uploadDirectory)) throw new IOException("微博图片暂存路径无效");
    Files.write(image, bytes);
    return image;
  }

  private record DownloadedImage(String contentType, byte[] bytes) {}

  private boolean hasSupportedImageSignature(byte[] bytes) {
    return (bytes.length >= 8 && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
            && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10)
        || (bytes.length >= 3 && bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8 && bytes[2] == (byte) 0xff)
        || (bytes.length >= 6 && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F')
        || (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
            && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P');
  }

  @Transactional
  protected Map<String, Object> enqueue(String owner, String datasetId, String type, String name, String url,
      String path, String text, String contentHash, String externalId, LocalDateTime publishedAt,
      LocalDateTime expiresAt) {
    KnowledgeSource duplicate = sources.selectOne(new QueryWrapper<KnowledgeSource>()
        .eq("dataset_id", datasetId).eq("source_type", type)
        .and(query -> query.eq("external_id", externalId).or().eq("content_hash", contentHash)));
    if (duplicate != null && !"FAILED".equals(duplicate.getStatus())) {
      if (path != null) deleteQuietly(Path.of(path));
      return Map.of("jobId", "", "sourceId", duplicate.getId(), "status", "DUPLICATE",
          "message", "该内容已经导入或正在处理中");
    }
    boolean retryFailed = duplicate != null;
    KnowledgeSource source = retryFailed ? duplicate : new KnowledgeSource();
    if (!retryFailed) source.setId(id());
    source.setDatasetId(datasetId);
    source.setSourceType(type);
    source.setExternalId(externalId);
    source.setTitle(name);
    source.setCanonicalUrl(url);
    source.setContentHash(contentHash);
    source.setPublishedAt(publishedAt);
    source.setImportedAt(LocalDateTime.now());
    source.setExpiresAt(expiresAt);
    source.setStatus("QUEUED");
    if (!retryFailed) {
      int inserted = sources.insertIgnore(source);
      if (inserted == 0) {
        // A parallel request may have inserted the same external ID/hash after our first lookup.
        // FOR UPDATE is a current read under MySQL REPEATABLE READ, so it sees that committed winner.
        KnowledgeSource racedDuplicate = sources.selectOne(new QueryWrapper<KnowledgeSource>()
            .eq("dataset_id", datasetId).eq("source_type", type)
            .and(query -> query.eq("external_id", externalId).or().eq("content_hash", contentHash))
            .last("LIMIT 1 FOR UPDATE"));
        if (racedDuplicate == null) throw new IllegalStateException("资料已被并发写入，但无法读取幂等记录");
        if (!"FAILED".equals(racedDuplicate.getStatus())) {
          if (path != null) deleteQuietly(Path.of(path));
          return Map.of("jobId", "", "sourceId", racedDuplicate.getId(), "status", "DUPLICATE",
              "message", "该内容已经导入或正在处理中");
        }
        source = racedDuplicate;
        source.setTitle(name);
        source.setCanonicalUrl(url);
        source.setContentHash(contentHash);
        source.setPublishedAt(publishedAt);
        source.setImportedAt(LocalDateTime.now());
        source.setExpiresAt(expiresAt);
        source.setStatus("QUEUED");
        retryFailed = true;
      }
    }
    if (retryFailed) {
      UpdateWrapper<KnowledgeSource> retry = new UpdateWrapper<KnowledgeSource>()
          .eq("id", source.getId()).eq("status", "FAILED");
      if (sources.update(source, retry) == 0) {
        if (path != null) deleteQuietly(Path.of(path));
        return Map.of("jobId", "", "sourceId", source.getId(), "status", "DUPLICATE",
            "message", "该内容已由另一请求重新加入索引队列");
      }
    }

    KnowledgeIngestionJob job = new KnowledgeIngestionJob();
    job.setId(id()); job.setOwnerUsername(owner); job.setDatasetId(datasetId); job.setSourceId(source.getId());
    job.setSourceType(type); job.setSourceName(limit(name, 250)); job.setSourceUrl(url); job.setStoragePath(path);
    job.setContentText(text); job.setStatus("QUEUED"); job.setCreatedAt(LocalDateTime.now()); job.setUpdatedAt(LocalDateTime.now());
    jobs.insert(job);
    publishAfterCommit(job.getId());
    return Map.of("jobId", job.getId(), "sourceId", source.getId(), "status", job.getStatus());
  }

  /** MySQL 提交后再发消息，避免消费者先读到尚未提交的 job；失败时由周期任务补发。 */
  private void publishAfterCommit(String jobId) {
    Runnable publish = () -> {
      try {
        rabbit.convertAndSend(KnowledgeQueueConfig.EXCHANGE, KnowledgeQueueConfig.ROUTING_KEY, Map.of("jobId", jobId));
      } catch (Exception error) {
        log.warn("Knowledge job stays queued and will be retried; jobId={}", jobId);
      }
    };
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      publish.run();
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override public void afterCommit() { publish.run(); }
    });
  }

  /** The job row also acts as a small recoverable dispatch record if Rabbit was unavailable at commit time. */
  @org.springframework.scheduling.annotation.Scheduled(fixedDelayString = "${app.knowledge.dispatch-retry-delay:30000}")
  public void republishStaleQueuedJobs() {
    LocalDateTime cutoff = LocalDateTime.now().minusSeconds(30);
    List<KnowledgeIngestionJob> queued = jobs.selectList(new QueryWrapper<KnowledgeIngestionJob>()
        .eq("status", "QUEUED").lt("updated_at", cutoff).orderByAsc("updated_at").last("LIMIT 50"));
    for (KnowledgeIngestionJob job : queued) {
      publishAfterCommit(job.getId());
      job.setUpdatedAt(LocalDateTime.now());
      jobs.updateById(job);
    }
  }

  private String fetchWebPage(String url) throws IOException {
    publicHttpUri(url);
    Connection connection = Jsoup.connect(url).userAgent("SpringCloudLearningKnowledgeBot/1.0")
        .timeout((int) Duration.ofSeconds(12).toMillis()).maxBodySize(2 * 1024 * 1024)
        .followRedirects(false).ignoreHttpErrors(false);
    var document = connection.get();
    document.select("script, style, noscript, nav, footer, header, iframe, form").remove();
    String title = document.title();
    String content = document.body() == null ? "" : document.body().text();
    return "网页标题：" + title + "\n来源：" + url + "\n抓取时间：" + LocalDateTime.now() + "\n\n" + content;
  }

  private URI publicHttpUri(String value) {
    try {
      URI uri = URI.create(value.trim()).normalize();
      if (!List.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
        throw new IllegalArgumentException("仅允许公开 HTTP/HTTPS 网页");
      }
      for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
            || address.isSiteLocalAddress() || address.isMulticastAddress()) {
          throw new IllegalArgumentException("网页地址不能指向本机或内网地址");
        }
      }
      return uri;
    } catch (Exception error) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "网址无效或不允许访问本机/内网地址");
    }
  }

  private void requireDataset(String id) {
    try { UUID.fromString(id); }
    catch (Exception error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dify datasetId 必须为 UUID"); }
    dify.requireManagedDataset(id);
  }

  private String safeName(String name) {
    if (name == null || name.isBlank()) return "upload";
    String value = Path.of(name.replace('\\', '/')).getFileName().toString();
    return limit(value.replaceAll("[^\\p{L}\\p{N}._ -]", "_"), 250);
  }

  private String extension(String name) {
    int dot = name.lastIndexOf('.');
    return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(java.util.Locale.ROOT);
  }

  private boolean isImage(String extension) {
    return List.of("png", "jpg", "jpeg", "gif", "webp").contains(extension);
  }

  private String sha256(byte[] data) {
    try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)); }
    catch (Exception error) { throw new IllegalStateException("SHA-256 not available", error); }
  }

  private LocalDateTime parseDate(String value) {
    if (value == null || value.isBlank()) return null;
    try { return OffsetDateTime.parse(value).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime(); }
    catch (Exception ignored) {
      try { return LocalDateTime.parse(value); }
      catch (Exception error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "publishedAt 请使用 ISO-8601 时间"); }
    }
  }

  private String id() { return UUID.randomUUID().toString(); }
  private String limit(String value, int max) {
    if (value == null) return "未知错误";
    return value.length() <= max ? value : value.substring(0, max);
  }
  private void deleteQuietly(Path path) { try { Files.deleteIfExists(path); } catch (IOException ignored) { log.warn("Unable to remove duplicate upload temp file"); } }
}
