package com.learning.cloud.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learning.cloud.entity.KnowledgeIngestionJob;
import com.learning.cloud.entity.KnowledgeSource;
import com.learning.cloud.mapper.KnowledgeIngestionJobMapper;
import com.learning.cloud.mapper.KnowledgeSourceMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import org.mockito.ArgumentCaptor;

class KnowledgeImageIngestionTest {
  @TempDir Path uploadDirectory;

  @Test
  void downloadsAuthorizedWeiboImageSafelyThenIndexesAndDeletesTemporaryFile() throws Exception {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    ImageOcrClient ocr = mock(ImageOcrClient.class);
    DifyImageCaptionClient caption = mock(DifyImageCaptionClient.class);
    KnowledgeIngestionJob job = new KnowledgeIngestionJob();
    job.setId("job-weibo-image");
    job.setDatasetId("dataset-1");
    job.setSourceId("source-weibo-image");
    job.setSourceType("WEIBO_IMAGE");
    job.setSourceName("微博 post-with-image 图片 1");
    job.setSourceUrl("https://8.8.8.8/image.png");
    KnowledgeSource source = new KnowledgeSource();
    byte[] png = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
    ExchangeFunction exchange = request -> reactor.core.publisher.Mono.just(ClientResponse.create(HttpStatus.OK)
        .header("Content-Type", "image/png")
        .body(Flux.just(new DefaultDataBufferFactory().wrap(png))).build());

    when(jobs.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
    when(jobs.selectById("job-weibo-image")).thenReturn(job);
    when(sources.selectById("source-weibo-image")).thenReturn(source);
    when(ocr.extract(any(Path.class))).thenReturn("授权微博图片中的文字");
    when(dify.createByText(eq("dataset-1"), eq("微博 post-with-image 图片 1"), any(String.class)))
        .thenReturn(new ObjectMapper().readTree("{\"document\":{\"id\":\"weibo-image-doc\"}}"));

    KnowledgeIngestionService service = new KnowledgeIngestionService(jobs, sources, dify, ocr, caption,
        mock(RabbitTemplate.class), WebClient.builder().exchangeFunction(exchange), new ObjectMapper(),
        uploadDirectory.toString(), 50_000_000, 10_000_000);
    service.process(Map.of("jobId", "job-weibo-image"));

    ArgumentCaptor<Path> capturedImage = ArgumentCaptor.forClass(Path.class);
    verify(ocr).extract(capturedImage.capture());
    Assertions.assertThat(Files.exists(capturedImage.getValue())).isFalse();
    verify(dify).createByText(eq("dataset-1"), eq("微博 post-with-image 图片 1"),
        contains("授权微博图片中的文字"));
    Assertions.assertThat(job.getStatus()).isEqualTo("INDEXING");
    Assertions.assertThat(job.getDifyDocumentId()).isEqualTo("weibo-image-doc");
  }

  @Test
  void extractsImageTextBeforeCreatingDifyDocument() throws Exception {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    ImageOcrClient ocr = mock(ImageOcrClient.class);
    DifyImageCaptionClient caption = mock(DifyImageCaptionClient.class);
    KnowledgeIngestionJob job = new KnowledgeIngestionJob();
    job.setId("job-1");
    job.setDatasetId("dataset-1");
    job.setSourceId("source-1");
    job.setSourceType("FILE");
    job.setSourceName("jjlin-jiangnan.png");
    Path image = Files.write(uploadDirectory.resolve("job-1.png"), new byte[] {1, 2, 3});
    job.setStoragePath(image.toString());
    KnowledgeSource source = new KnowledgeSource();

    when(jobs.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
    when(jobs.selectById("job-1")).thenReturn(job);
    when(sources.selectById("source-1")).thenReturn(source);
    when(ocr.extract(image)).thenReturn("林俊杰《江南》发行日期：2004-06-04");
    when(caption.isConfigured()).thenReturn(true);
    when(caption.describe(image, "jjlin-jiangnan.png")).thenReturn("专辑资料截图，显示歌曲《江南》及发行日期");
    when(dify.createByText(eq("dataset-1"), eq("jjlin-jiangnan.png"), any(String.class)))
        .thenReturn(new ObjectMapper().readTree("{\"document\":{\"id\":\"doc-1\"},\"batch\":\"batch-1\"}"));

    KnowledgeIngestionService service = new KnowledgeIngestionService(jobs, sources, dify, ocr, caption,
        mock(RabbitTemplate.class), WebClient.builder(), new ObjectMapper(), uploadDirectory.toString(),
        50_000_000, 10_000_000);
    service.process(Map.of("jobId", "job-1"));

    verify(ocr).extract(image);
    verify(dify).createByText(eq("dataset-1"), eq("jjlin-jiangnan.png"),
        contains("林俊杰《江南》发行日期：2004-06-04"));
    verify(dify).createByText(eq("dataset-1"), eq("jjlin-jiangnan.png"),
        contains("专辑资料截图，显示歌曲《江南》及发行日期"));
    verify(dify, never()).createByFile(eq("dataset-1"), any(Path.class), eq("jjlin-jiangnan.png"));
    verify(jobs).updateById(job);
    verify(sources).updateById(source);
    org.junit.jupiter.api.Assertions.assertEquals("INDEXING", job.getStatus());
    org.junit.jupiter.api.Assertions.assertEquals("doc-1", job.getDifyDocumentId());
    org.junit.jupiter.api.Assertions.assertEquals("batch-1", job.getDifyBatchId());
    org.junit.jupiter.api.Assertions.assertFalse(Files.exists(image));
  }

  @Test
  void indexesPureImageUsingDifyVisionWhenOcrHasNoText() throws Exception {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    ImageOcrClient ocr = mock(ImageOcrClient.class);
    DifyImageCaptionClient caption = mock(DifyImageCaptionClient.class);
    KnowledgeIngestionJob job = new KnowledgeIngestionJob();
    job.setId("job-2");
    job.setDatasetId("dataset-1");
    job.setSourceId("source-2");
    job.setSourceType("FILE");
    job.setSourceName("jjlin-stage-photo.webp");
    Path image = Files.write(uploadDirectory.resolve("job-2.webp"), new byte[] {4, 5, 6});
    job.setStoragePath(image.toString());

    when(jobs.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
    when(jobs.selectById("job-2")).thenReturn(job);
    when(sources.selectById("source-2")).thenReturn(new KnowledgeSource());
    when(ocr.extract(image)).thenReturn("");
    when(caption.isConfigured()).thenReturn(true);
    when(caption.describe(image, "jjlin-stage-photo.webp")).thenReturn("一名身穿银蓝色战衣的英雄站在蓝天下");
    when(dify.createByText(eq("dataset-1"), eq("jjlin-stage-photo.webp"), any(String.class)))
        .thenReturn(new ObjectMapper().readTree("{\"document\":{\"id\":\"doc-2\"},\"batch\":\"batch-2\"}"));

    KnowledgeIngestionService service = new KnowledgeIngestionService(jobs, sources, dify, ocr, caption,
        mock(RabbitTemplate.class), WebClient.builder(), new ObjectMapper(), uploadDirectory.toString(),
        50_000_000, 10_000_000);
    service.process(Map.of("jobId", "job-2"));

    verify(caption).describe(image, "jjlin-stage-photo.webp");
    verify(dify).createByText(eq("dataset-1"), eq("jjlin-stage-photo.webp"),
        contains("一名身穿银蓝色战衣的英雄站在蓝天下"));
    org.junit.jupiter.api.Assertions.assertEquals("INDEXING", job.getStatus());
    org.junit.jupiter.api.Assertions.assertFalse(Files.exists(image));
  }

  @Test
  void fallsBackToOcrTextWhenDifyVisionIsUnavailable() throws Exception {
    KnowledgeIngestionJobMapper jobs = mock(KnowledgeIngestionJobMapper.class);
    KnowledgeSourceMapper sources = mock(KnowledgeSourceMapper.class);
    DifyKnowledgeClient dify = mock(DifyKnowledgeClient.class);
    ImageOcrClient ocr = mock(ImageOcrClient.class);
    DifyImageCaptionClient caption = mock(DifyImageCaptionClient.class);
    KnowledgeIngestionJob job = new KnowledgeIngestionJob();
    job.setId("job-3");
    job.setDatasetId("dataset-1");
    job.setSourceId("source-3");
    job.setSourceType("FILE");
    job.setSourceName("jjlin-lyrics.png");
    Path image = Files.write(uploadDirectory.resolve("job-3.png"), new byte[] {7, 8, 9});
    job.setStoragePath(image.toString());

    when(jobs.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
    when(jobs.selectById("job-3")).thenReturn(job);
    when(sources.selectById("source-3")).thenReturn(new KnowledgeSource());
    when(ocr.extract(image)).thenReturn("歌词截图：不懂爱恨情仇煎熬的我们");
    when(caption.isConfigured()).thenReturn(true);
    doThrow(new IllegalStateException("Dify unavailable")).when(caption).describe(image, "jjlin-lyrics.png");
    when(dify.createByText(eq("dataset-1"), eq("jjlin-lyrics.png"), any(String.class)))
        .thenReturn(new ObjectMapper().readTree("{\"document\":{\"id\":\"doc-3\"},\"batch\":\"batch-3\"}"));

    KnowledgeIngestionService service = new KnowledgeIngestionService(jobs, sources, dify, ocr, caption,
        mock(RabbitTemplate.class), WebClient.builder(), new ObjectMapper(), uploadDirectory.toString(),
        50_000_000, 10_000_000);
    service.process(Map.of("jobId", "job-3"));

    verify(dify).createByText(eq("dataset-1"), eq("jjlin-lyrics.png"), contains("歌词截图：不懂爱恨情仇煎熬的我们"));
    org.junit.jupiter.api.Assertions.assertEquals("INDEXING", job.getStatus());
  }
}
