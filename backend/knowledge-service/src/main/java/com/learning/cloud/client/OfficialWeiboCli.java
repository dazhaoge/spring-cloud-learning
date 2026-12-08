package com.learning.cloud.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.function.Function;

/** Runs the official Weibo CLI with machine-readable output and no shell interpolation. */
@Component
public class OfficialWeiboCli {
  private static final int MAX_OUTPUT_BYTES = 5 * 1024 * 1024;
  private static final Duration PROCESS_TIMEOUT = Duration.ofSeconds(35);
  private final ObjectMapper json;
  private final String nodeExecutable;
  private final String scriptOverride;
  private final String accessToken;
  private final String refreshToken;
  private final String targetUserId;
  private final String group;
  private final String action;
  private final int pageSize;
  private final Function<List<String>, JsonNode> processExecutor;
  private volatile JsonNode cachedMetadata;

  @Autowired
  public OfficialWeiboCli(ObjectMapper json,
      @Value("${app.weibo.cli-node:node}") String nodeExecutable,
      @Value("${app.weibo.cli-script:}") String scriptOverride,
      @Value("${app.weibo.cli-token:}") String accessToken,
      @Value("${app.weibo.cli-refresh-token:}") String refreshToken,
      @Value("${app.weibo.target-user-id:}") String targetUserId,
      @Value("${app.weibo.cli-group:statuses}") String group,
      @Value("${app.weibo.cli-action:user_timeline/other}") String action,
      @Value("${app.weibo.cli-page-size:20}") int pageSize) {
    this(json, nodeExecutable, scriptOverride, accessToken, refreshToken, targetUserId, group, action, pageSize, null);
  }

  OfficialWeiboCli(ObjectMapper json, String nodeExecutable, String scriptOverride, String accessToken,
      String refreshToken, String targetUserId, String group, String action,
      int pageSize, Function<List<String>, JsonNode> processExecutor) {
    this.json = json;
    this.nodeExecutable = nodeExecutable;
    this.scriptOverride = scriptOverride;
    this.accessToken = accessToken;
    this.refreshToken = refreshToken;
    this.targetUserId = targetUserId;
    this.group = group;
    this.action = action;
    this.pageSize = Math.max(1, Math.min(100, pageSize));
    this.processExecutor = processExecutor;
  }

  public boolean isConfigured() {
    return (!accessToken.isBlank() || !refreshToken.isBlank()) && !resolveScript().isBlank();
  }

  public boolean isReady() {
    boolean targetUserRequired = "statuses".equalsIgnoreCase(group)
        && "user_timeline/other".equalsIgnoreCase(action);
    return !group.isBlank() && !action.isBlank() && isConfigured()
        && (!targetUserRequired || !targetUserId.isBlank());
  }

  public AuthorizedWeiboApiClient.WeiboPage fetch(java.time.LocalDateTime since,
      java.time.LocalDateTime until, int page, AuthorizedWeiboApiClient parser) {
    return fetch(since, until, page, null, parser);
  }

  public AuthorizedWeiboApiClient.WeiboPage fetch(java.time.LocalDateTime since,
      java.time.LocalDateTime until, int page, String cursor, AuthorizedWeiboApiClient parser) {
    JsonNode metadata = commandMetadata();
    Set<String> flags = readFlags(metadata);
    List<String> args = new ArrayList<>(List.of(group, action, "--output", "json"));
    addIfPresent(args, flags, List.of("count", "limit", "page_size", "per_page"), String.valueOf(pageSize));
    if (hasAny(flags, List.of("page", "page_num", "page_no"))) {
      addIfPresent(args, flags, List.of("page", "page_num", "page_no"), String.valueOf(page));
    } else if (flags.contains("cursor")) {
      addIfPresent(args, flags, List.of("cursor"), cursor == null || cursor.isBlank() ? "0" : cursor);
    } else {
      throw new IllegalStateException("官方微博接口没有暴露页码或游标参数，不能安全续传分页同步");
    }
    addIfPresent(args, flags, List.of("since", "since_time", "start_date"), since.toString());
    addIfPresent(args, flags, List.of("until", "until_time", "end_date"), until.toString());
    addUnixTimeIfPresent(args, flags, List.of("start_time"), since);
    addUnixTimeIfPresent(args, flags, List.of("end_time"), until);
    if (!targetUserId.isBlank()) {
      addIfPresent(args, flags, List.of("uid", "user_id", "userId"), targetUserId);
    }
    validateRequiredFlags(metadata, args);
    JsonNode response = invoke(args);
    AuthorizedWeiboApiClient.WeiboPage result = parser.parseCliResponse(response, page, pageSize);
    if (!hasAny(flags, List.of("page", "page_num", "page_no"))
        && result.hasMore() && result.nextCursor().isBlank()) {
      throw new IllegalStateException("微博接口声明还有下一页，但没有返回 next_cursor，已停止同步以避免重复读取");
    }
    return result;
  }

  private JsonNode commandMetadata() {
    JsonNode cached = cachedMetadata;
    if (cached != null) return cached;
    synchronized (this) {
      if (cachedMetadata == null) {
        JsonNode response = invoke(List.of("commands", "show", group, action, "--output", "json"));
        if (readFlags(response).isEmpty()) throw new IllegalStateException("官方微博 CLI 未返回该时间线命令的参数定义");
        cachedMetadata = response.deepCopy();
      }
      return cachedMetadata;
    }
  }

  private Set<String> readFlags(JsonNode metadata) {
    JsonNode command = metadata.path("command").isObject() ? metadata.path("command") : metadata;
    JsonNode flags = command.path("flags");
    Set<String> names = new HashSet<>();
    if (flags.isArray()) {
      flags.forEach(flag -> {
        String name = flag.path("name").asText("").trim();
        if (!name.isBlank()) names.add(name.toLowerCase(Locale.ROOT));
      });
    }
    return Set.copyOf(names);
  }

  private void validateRequiredFlags(JsonNode metadata, List<String> args) {
    JsonNode command = metadata.path("command").isObject() ? metadata.path("command") : metadata;
    JsonNode definitions = command.path("flags");
    if (!definitions.isArray()) return;
    Set<String> supplied = new HashSet<>();
    for (String arg : args) if (arg.startsWith("--")) supplied.add(arg.substring(2).toLowerCase(Locale.ROOT));
    for (JsonNode flag : definitions) {
      if (!flag.path("required").asBoolean(false)) continue;
      String name = flag.path("name").asText("").toLowerCase(Locale.ROOT);
      boolean supported = supplied.contains(name)
          || (Set.of("uid", "user_id", "userid").contains(name) && !targetUserId.isBlank());
      if (!supported) throw new IllegalStateException("官方微博时间线要求额外参数 --" + name
          + "；请设置 WEIBO_TARGET_USER_ID 或核对该账号的时间线权限");
    }
  }

  private void addIfPresent(List<String> args, Set<String> flags, List<String> names, String value) {
    for (String candidate : names) {
      String normalized = candidate.toLowerCase(Locale.ROOT);
      if (flags.contains(normalized)) {
        args.add("--" + normalized);
        args.add(value);
        return;
      }
    }
  }

  /** Official CLI time-line filters use Unix seconds for start_time/end_time. */
  private void addUnixTimeIfPresent(List<String> args, Set<String> flags, List<String> names,
      java.time.LocalDateTime value) {
    addIfPresent(args, flags, names, String.valueOf(value.toEpochSecond(ZoneOffset.UTC)));
  }

  private boolean hasAny(Set<String> flags, List<String> names) {
    return names.stream().anyMatch(name -> flags.contains(name.toLowerCase(Locale.ROOT)));
  }

  private JsonNode invoke(List<String> args) {
    if (processExecutor != null) return processExecutor.apply(List.copyOf(args));
    String script = resolveScript();
    if (script.isBlank()) throw new IllegalStateException("未找到官方微博 CLI；请安装 @weibo-ai/weibo-cli 并设置 WEIBO_CLI_SCRIPT");
    List<String> command = new ArrayList<>(List.of(nodeExecutable, script));
    command.addAll(args);
    ProcessBuilder builder = new ProcessBuilder(command);
    var environment = builder.environment();
    var inherited = System.getenv();
    environment.clear();
    for (String key : List.of("PATH", "SystemRoot", "WINDIR", "ComSpec", "APPDATA", "LOCALAPPDATA",
        "USERPROFILE", "HOME", "TEMP", "TMP", "LANG", "NODE_ENV")) {
      String value = inherited.get(key);
      if (value != null) environment.put(key, value);
    }
    if (!accessToken.isBlank()) builder.environment().put("WEIBO_CLI_TOKEN", accessToken);
    if (!refreshToken.isBlank()) builder.environment().put("WEIBO_CLI_REFRESH_TOKEN", refreshToken);
    Process process;
    try {
      process = builder.start();
      CompletableFuture<String> stdout = readAsync(process.getInputStream());
      CompletableFuture<String> stderr = readAsync(process.getErrorStream());
      if (!process.waitFor(PROCESS_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
        process.destroyForcibly();
        throw new IllegalStateException("官方微博 CLI 执行超过 35 秒，已终止本次命令");
      }
      String out = stdout.get(5, TimeUnit.SECONDS);
      String err = redact(stderr.get(5, TimeUnit.SECONDS));
      if (process.exitValue() != 0) {
        throw new IllegalStateException(err.isBlank() ? "官方微博 CLI 执行失败" : limit(err, 1200));
      }
      return json.readTree(out);
    } catch (TimeoutException error) {
      throw new IllegalStateException("官方微博 CLI 输出读取超时", error);
    } catch (Exception error) {
      if (error instanceof IllegalStateException state) throw state;
      throw new IllegalStateException("无法执行官方微博 CLI：" + error.getMessage(), error);
    }
  }

  private CompletableFuture<String> readAsync(InputStream stream) {
    return CompletableFuture.supplyAsync(() -> {
      try (stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = stream.read(buffer)) >= 0) {
          if (total < MAX_OUTPUT_BYTES) {
            int accepted = Math.min(read, MAX_OUTPUT_BYTES - total);
            output.write(buffer, 0, accepted);
            total += accepted;
          }
        }
        if (total >= MAX_OUTPUT_BYTES) throw new IOException("CLI 输出超过 5 MB 限制");
        return output.toString(StandardCharsets.UTF_8);
      } catch (IOException error) {
        throw new java.util.concurrent.CompletionException(error);
      }
    });
  }

  private String resolveScript() {
    if (!scriptOverride.isBlank()) return Files.isRegularFile(Path.of(scriptOverride)) ? scriptOverride : "";
    String appData = System.getenv("APPDATA");
    Path script = appData == null || appData.isBlank()
        ? Path.of("/usr/local/lib/node_modules/@weibo-ai/weibo-cli/dist/index.js")
        : Path.of(appData, "npm", "node_modules", "@weibo-ai", "weibo-cli", "dist", "index.js");
    return Files.isRegularFile(script) ? script.toString() : "";
  }

  private String redact(String value) {
    String result = value;
    if (!accessToken.isBlank()) result = result.replace(accessToken, "[redacted]");
    if (!refreshToken.isBlank()) result = result.replace(refreshToken, "[redacted]");
    return result;
  }

  private String limit(String value, int max) { return value.length() <= max ? value : value.substring(0, max); }
}
