package com.learning.cloud.config;

import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CommerceMessagingConfiguration {
  @Bean Jackson2JsonMessageConverter commerceJsonMessageConverter() {
    return new Jackson2JsonMessageConverter();
  }
}
