package com.learning.cloud.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

/** Sends bounded image bytes to the local OCR sidecar; extracted text is then indexed by Dify. */
@Service
public class ImageOcrClient {
  private final WebClient client;
  private final String baseUrl;

  public ImageOcrClient(WebClient.Builder builder,
      @Value("${app.knowledge.ocr-url:http://localhost:8086}") String baseUrl) {
    this.client = builder.build();
    this.baseUrl = baseUrl.replaceAll("/$", "");
  }

  public String extract(Path image) throws IOException {
    OcrResult result = client.post().uri(baseUrl + "/ocr")
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .bodyValue(Files.readAllBytes(image))
        .retrieve()
        .bodyToMono(OcrResult.class)
        .block(Duration.ofSeconds(35));
    if (result == null || result.text() == null) {
      throw new IllegalStateException("本地 OCR 服务没有返回识别文本");
    }
    return result.text().trim();
  }

  private record OcrResult(String text) {}
}
