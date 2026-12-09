package com.learning.cloud.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

/** Uses the published Dify vision chatflow to describe and transcribe uploaded images. */
@Service
public class DifyImageCaptionClient {
  private static final String IMPORT_USER_PREFIX = "knowledge-image-import-";
  private final WebClient client;
  private final String baseUrl;
  private final String chatApiKey;

  public DifyImageCaptionClient(WebClient.Builder builder,
      @Value("${app.dify.base-url:http://localhost/v1}") String baseUrl,
      @Value("${app.dify.chat-api-key:}") String chatApiKey) {
    this.client = builder.build();
    this.baseUrl = baseUrl.replaceAll("/$", "");
    this.chatApiKey = chatApiKey;
  }

  public boolean isConfigured() {
    return chatApiKey != null && !chatApiKey.isBlank();
  }

  public String describe(Path image, String fileName) {
    if (!isConfigured()) return "";
    try {
      // Dify memory is enabled for chat, so give each indexing request its own identity to prevent
      // one imported image from becoming context for a later, unrelated image.
      String requestUser = IMPORT_USER_PREFIX + UUID.randomUUID();
      MultipartBodyBuilder upload = new MultipartBodyBuilder();
      upload.part("file", new FileSystemResource(image)).filename(fileName)
          .contentType(imageMediaType(fileName));
      upload.part("user", requestUser);
      JsonNode uploaded = client.post().uri(baseUrl + "/files/upload")
          .contentType(MediaType.MULTIPART_FORM_DATA)
          .header("Authorization", "Bearer " + chatApiKey)
          .body(BodyInserters.fromMultipartData(upload.build()))
          .retrieve().bodyToMono(JsonNode.class).block(Duration.ofSeconds(45));
      String uploadId = uploaded == null ? "" : uploaded.path("id").asText("");
      if (uploadId.isBlank()) throw new IllegalStateException("Dify 未返回图片上传 ID");

      Map<String, Object> request = Map.of(
          "inputs", Map.of(),
          "query", "[[KNOWLEDGE_IMAGE_IMPORT]] 请依据附加图片生成可检索的客观描述，并准确抄录图片中清晰可见的文字。",
          "response_mode", "blocking",
          "user", requestUser,
          "files", List.of(Map.of("type", "image", "transfer_method", "local_file", "upload_file_id", uploadId)));
      JsonNode response = client.post().uri(baseUrl + "/chat-messages")
          .contentType(MediaType.APPLICATION_JSON)
          .header("Authorization", "Bearer " + chatApiKey)
          .bodyValue(request)
          .retrieve().bodyToMono(JsonNode.class).block(Duration.ofSeconds(90));
      String answer = response == null ? "" : response.path("answer").asText("").trim();
      if (answer.isBlank()) throw new IllegalStateException("Dify 视觉模型没有返回图片描述");
      return answer.length() > 20_000 ? answer.substring(0, 20_000) : answer;
    } catch (Exception error) {
      throw new IllegalStateException("Dify 图片视觉描述失败", error);
    }
  }

  private MediaType imageMediaType(String fileName) {
    String extension = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    return switch (extension) {
      case "png" -> MediaType.IMAGE_PNG;
      case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
      case "gif" -> MediaType.IMAGE_GIF;
      case "webp" -> MediaType.parseMediaType("image/webp");
      default -> MediaType.APPLICATION_OCTET_STREAM;
    };
  }
}
