package com.learning.cloud.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 声明持久化订单队列、死信队列和路由关系。 */
@Configuration
public class RabbitMqConfig {
  public static final String EXCHANGE = "learning.seckill.exchange";
  public static final String QUEUE = "learning.seckill.order";
  public static final String ROUTING_KEY = "seckill.order.created";
  public static final String DEAD_QUEUE = "learning.seckill.order.dead";

  @Bean DirectExchange seckillExchange() { return new DirectExchange(EXCHANGE, true, false); }
  @Bean Queue seckillOrderQueue() { return QueueBuilder.durable(QUEUE).deadLetterExchange("").deadLetterRoutingKey(DEAD_QUEUE).build(); }
  @Bean Queue seckillDeadQueue() { return QueueBuilder.durable(DEAD_QUEUE).build(); }
  @Bean Binding seckillOrderBinding() { return BindingBuilder.bind(seckillOrderQueue()).to(seckillExchange()).with(ROUTING_KEY); }
  @Bean MessageConverter rabbitMessageConverter() {
    Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
    DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
    typeMapper.setTrustedPackages("com.learning.cloud.dto");
    converter.setJavaTypeMapper(typeMapper);
    return converter;
  }

  /** 死信补偿依赖 Redis 和 MySQL；暂时不可用时保留并重投消息，不能丢弃补偿任务。 */
  @Bean SimpleRabbitListenerContainerFactory deadLetterListenerFactory(
      ConnectionFactory connectionFactory, MessageConverter rabbitMessageConverter) {
    SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
    factory.setConnectionFactory(connectionFactory);
    factory.setMessageConverter(rabbitMessageConverter);
    factory.setDefaultRequeueRejected(true);
    return factory;
  }
}
