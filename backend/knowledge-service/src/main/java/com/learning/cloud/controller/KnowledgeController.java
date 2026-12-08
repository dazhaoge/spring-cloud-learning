package com.learning.cloud.controller;

import com.learning.cloud.dto.WebsiteImportDto;
import com.learning.cloud.dto.WeiboImportDto;
import com.learning.cloud.service.DifyKnowledgeClient;
import com.learning.cloud.service.DifyImageCaptionClient;
import com.learning.cloud.service.KnowledgeIngestionService;
import com.learning.cloud.service.KnowledgeMaintenanceService;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.vo.KnowledgeDatasetVo;
import com.learning.cloud.vo.KnowledgeSourceVo;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {
  private final DifyKnowledgeClient dify;
  private final DifyImageCaptionClient imageCaption;
  private final KnowledgeIngestionService ingestion;
  private final KnowledgeMaintenanceService maintenance;
  public KnowledgeController(DifyKnowledgeClient dify, DifyImageCaptionClient imageCaption, KnowledgeIngestionService ingestion,
      KnowledgeMaintenanceService maintenance) {
    this.dify = dify;
    this.imageCaption = imageCaption;
    this.ingestion = ingestion;
    this.maintenance = maintenance;
  }
  @GetMapping("/connection")
  @PreAuthorize("hasAuthority('knowledge:read')")
  public Map<String, Object> connection() {
    Map<String, Object> status = new java.util.HashMap<>(dify.status());
    status.put("imageCaptionConfigured", imageCaption.isConfigured());
    status.put("weiboSyncConfigured", maintenance.isWeiboSyncConfigured());
    return status;
  }
  @GetMapping("/datasets")
  @PreAuthorize("hasAuthority('knowledge:read')")
  public List<KnowledgeDatasetVo> datasets(@RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int limit) {
    return dify.datasets(Math.max(1, page), Math.min(100, Math.max(1, limit)));
  }

  @GetMapping("/sources")
  @PreAuthorize("hasAuthority('knowledge:read')")
  public PageResult<KnowledgeSourceVo> sources(@RequestParam String datasetId,
      @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
    return ingestion.listSources(datasetId, page, size);
  }

  @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("hasAuthority('knowledge:import')")
  public Map<String, Object> upload(Principal principal, @RequestParam String datasetId,
      @RequestPart("file") MultipartFile file) {
    return ingestion.submitFile(principal.getName(), datasetId, file);
  }

  @PostMapping("/documents/web")
  @PreAuthorize("hasAuthority('knowledge:import')")
  public Map<String, Object> importWebsite(Principal principal, @Valid @RequestBody WebsiteImportDto request) {
    return ingestion.submitWebsite(principal.getName(), request);
  }

  @PostMapping("/documents/weibo")
  @PreAuthorize("hasAuthority('knowledge:import')")
  public Map<String, Object> importWeibo(Principal principal, @Valid @RequestBody WeiboImportDto request) {
    return ingestion.submitWeibo(principal.getName(), request);
  }

  @PostMapping("/weibo/sync")
  @PreAuthorize("hasAuthority('knowledge:sync')")
  public Map<String, Object> syncWeibo(Principal principal) {
    return maintenance.submitWeiboSync(principal.getName());
  }

  @PostMapping("/weibo/sync/{jobId}/retry")
  @PreAuthorize("hasAuthority('knowledge:sync')")
  public Map<String, Object> retryWeiboSync(@PathVariable String jobId) {
    return maintenance.retryWeiboSync(jobId);
  }

  @GetMapping("/weibo/sync/{jobId}")
  @PreAuthorize("hasAuthority('knowledge:sync')")
  public Map<String, Object> weiboSyncJob(@PathVariable String jobId) {
    return maintenance.getWeiboSyncJob(jobId);
  }

  @GetMapping("/weibo/sync/latest")
  @PreAuthorize("hasAuthority('knowledge:sync')")
  public Map<String, Object> latestWeiboSyncJob() {
    return maintenance.getLatestWeiboSyncJob();
  }

  @GetMapping("/jobs")
  @PreAuthorize("hasAuthority('knowledge:read')")
  public List<Map<String, Object>> jobs(Principal principal, @RequestParam(defaultValue = "30") int limit) {
    return ingestion.listJobs(principal.getName(), limit);
  }

  @GetMapping("/jobs/{jobId}")
  @PreAuthorize("hasAuthority('knowledge:read')")
  public Map<String, Object> job(Principal principal, @PathVariable String jobId) {
    return ingestion.getJob(principal.getName(), jobId);
  }
}
