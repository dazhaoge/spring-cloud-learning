package com.learning.cloud.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.interceptor.RetryOperationsInterceptor;

@Configuration
public class KnowledgeQueueConfig {
  public static final String EXCHANGE = "knowledge.ingestion";
  public static final String QUEUE = "knowledge.ingestion.queue";
  public static final String ROUTING_KEY = "knowledge.ingest";
  public static final String DEAD_EXCHANGE = "knowledge.ingestion.dlx";
  public static final String DEAD_QUEUE = "knowledge.ingestion.dlq";
  public static final String WEIBO_SYNC_QUEUE = "knowledge.weibo.sync.queue";
  public static final String WEIBO_SYNC_ROUTING_KEY = "knowledge.weibo.sync";
  public static final String WEIBO_SYNC_DEAD_QUEUE = "knowledge.weibo.sync.dlq";

  @Bean DirectExchange knowledgeExchange() { return new DirectExchange(EXCHANGE, true, false); }
  @Bean DirectExchange knowledgeDeadLetterExchange() { return new DirectExchange(DEAD_EXCHANGE, true, false); }
  @Bean Queue knowledgeQueue() {
    return QueueBuilder.durable(QUEUE).deadLetterExchange(DEAD_EXCHANGE).deadLetterRoutingKey(DEAD_QUEUE).build();
  }
  @Bean Queue knowledgeDeadLetterQueue() { return QueueBuilder.durable(DEAD_QUEUE).build(); }
  @Bean Queue weiboSyncQueue() {
    return QueueBuilder.durable(WEIBO_SYNC_QUEUE).deadLetterExchange(DEAD_EXCHANGE)
        .deadLetterRoutingKey(WEIBO_SYNC_DEAD_QUEUE).build();
  }
  @Bean Queue weiboSyncDeadLetterQueue() { return QueueBuilder.durable(WEIBO_SYNC_DEAD_QUEUE).build(); }
  @Bean Binding knowledgeBinding() { return BindingBuilder.bind(knowledgeQueue()).to(knowledgeExchange()).with(ROUTING_KEY); }
  @Bean Binding knowledgeDeadLetterBinding() {
    return BindingBuilder.bind(knowledgeDeadLetterQueue()).to(knowledgeDeadLetterExchange()).with(DEAD_QUEUE);
  }
  @Bean Binding weiboSyncBinding() {
    return BindingBuilder.bind(weiboSyncQueue()).to(knowledgeExchange()).with(WEIBO_SYNC_ROUTING_KEY);
  }
  @Bean Binding weiboSyncDeadLetterBinding() {
    return BindingBuilder.bind(weiboSyncDeadLetterQueue()).to(knowledgeDeadLetterExchange()).with(WEIBO_SYNC_DEAD_QUEUE);
  }
  @Bean Jackson2JsonMessageConverter rabbitMessageConverter() { return new Jackson2JsonMessageConverter(); }
  @Bean RetryOperationsInterceptor knowledgeRetryInterceptor() {
    return RetryInterceptorBuilder.stateless().maxAttempts(3).backOffOptions(1_000, 2.0, 10_000)
        .recoverer(new RejectAndDontRequeueRecoverer()).build();
  }
  @Bean SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
      SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory,
      RetryOperationsInterceptor knowledgeRetryInterceptor) {
    SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
    configurer.configure(factory, connectionFactory);
    factory.setAdviceChain(knowledgeRetryInterceptor);
    return factory;
  }
}
