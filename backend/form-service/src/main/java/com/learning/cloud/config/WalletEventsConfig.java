package com.learning.cloud.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 钱包投影队列持久化；重复消息由消费端 event_id 唯一键去重。 */
@Configuration
public class WalletEventsConfig {
  public static final String EXCHANGE = "learning.wallet.exchange";
  public static final String QUEUE = "learning.wallet.projection";
  public static final String ROUTING_KEY = "wallet.transfer.committed";
  public static final String DEAD_EXCHANGE = "learning.wallet.dead.exchange";
  public static final String DEAD_QUEUE = "learning.wallet.projection.dead";
  public static final String DEAD_ROUTING_KEY = "wallet.projection.dead";

  @Bean DirectExchange walletExchange() { return new DirectExchange(EXCHANGE, true, false); }
  @Bean Queue walletProjectionQueue() {
    return QueueBuilder.durable(QUEUE).deadLetterExchange(DEAD_EXCHANGE).deadLetterRoutingKey(DEAD_ROUTING_KEY).build();
  }
  @Bean DirectExchange walletDeadExchange() { return new DirectExchange(DEAD_EXCHANGE, true, false); }
  @Bean Queue walletProjectionDeadQueue() { return QueueBuilder.durable(DEAD_QUEUE).build(); }
  @Bean Binding walletProjectionDeadBinding() {
    return BindingBuilder.bind(walletProjectionDeadQueue()).to(walletDeadExchange()).with(DEAD_ROUTING_KEY);
  }
  @Bean Binding walletProjectionBinding() {
    return BindingBuilder.bind(walletProjectionQueue()).to(walletExchange()).with(ROUTING_KEY);
  }

  @Bean SimpleRabbitListenerContainerFactory walletProjectionListenerFactory(
      SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory,
      MessageConverter rabbitMessageConverter) {
    SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
    configurer.configure(factory, connectionFactory); // 继承 application.yml 的三次重试与退避配置。
    factory.setMessageConverter(rabbitMessageConverter);
    factory.setDefaultRequeueRejected(false);
    return factory;
  }
}
