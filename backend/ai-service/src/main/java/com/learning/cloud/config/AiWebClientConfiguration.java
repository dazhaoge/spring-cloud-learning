package com.learning.cloud.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.reactive.function.client.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import reactor.netty.http.client.HttpClient;
import io.netty.channel.ChannelOption;

/** Apply a connection deadline while leaving long-lived SSE responses open until completion or Stop. */
@Configuration
public class AiWebClientConfiguration {
  @Bean
  WebClientCustomizer aiOutboundConnectionTimeout(
      @Value("${app.dify.connect-timeout:5s}") Duration connectTimeout) {
    int timeoutMillis = Math.toIntExact(connectTimeout.toMillis());
    return builder -> builder.clientConnector(new ReactorClientHttpConnector(
        HttpClient.create().option(ChannelOption.CONNECT_TIMEOUT_MILLIS, timeoutMillis)));
  }
}
